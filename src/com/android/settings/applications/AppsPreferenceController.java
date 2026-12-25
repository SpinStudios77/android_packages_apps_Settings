/*
 * Copyright (C) 2021 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.applications;

import static com.android.settings.spa.app.appinfo.AppInfoSettingsProvider.startAppInfoSettings;

import android.app.Application;
import android.app.usage.UsageStats;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.icu.text.RelativeDateTimeFormatter;
import android.os.PowerManager;
import android.text.TextUtils;
import android.util.ArrayMap;

import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleObserver;
import androidx.lifecycle.OnLifecycleEvent;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.recyclerview.widget.RecyclerView;

import com.android.settings.R;
import com.android.settings.applications.manageapplications.ManageApplications;
import com.android.settings.applications.manageapplications.ManageApplicationsUtil;
import com.android.settings.core.BasePreferenceController;
import com.android.settings.spa.SpaActivity;
import com.android.settingslib.Utils;
import com.android.settingslib.applications.ApplicationsState;
import com.android.settingslib.utils.StringUtil;
import com.android.settingslib.utils.ThreadUtils;
import com.android.settingslib.widget.AppPreference;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * This controller displays up to four recently used apps.
 * If there is no recently used app, we only show up an "App Info" preference.
 */
public class AppsPreferenceController extends BasePreferenceController implements
        LifecycleObserver {

    public static final int SHOW_RECENT_APP_COUNT = 4;

    @VisibleForTesting
    static final String KEY_RECENT_APPS_CATEGORY = "recent_apps_category";
    @VisibleForTesting
    static final String KEY_GENERAL_CATEGORY = "general_category";
    @VisibleForTesting
    static final String KEY_ALL_APP_INFO = "all_app_infos";
    @VisibleForTesting
    static final String KEY_SEE_ALL = "see_all_apps";
    /** Beginning of the keys of the empty rows that wait for the recent apps. */
    private static final String KEY_PLACEHOLDER = "recent_app_placeholder_";

    private final ApplicationsState mApplicationsState;

    @VisibleForTesting
    List<RecentAppStatsMixin.UsageStatsWrapper> mRecentApps = new ArrayList<>();
    /** Installed app count for the "See all" title, or -1 until counted. */
    private int mAppsCount = -1;
    /** Incremented per refresh so a slow background load can't overwrite a newer one. */
    private int mLoadGeneration;
    @VisibleForTesting
    PreferenceCategory mRecentAppsCategory;
    @VisibleForTesting
    PreferenceCategory mGeneralCategory;
    @VisibleForTesting
    Preference mAllAppsInfoPref;
    @VisibleForTesting
    Preference mSeeAllPref;

    private Fragment mHost;
    private boolean mInitialLaunch = false;

    public AppsPreferenceController(Context context) {
        super(context, KEY_RECENT_APPS_CATEGORY);
        mApplicationsState = ApplicationsState.getInstance(
                (Application) mContext.getApplicationContext());
    }

    public void setFragment(Fragment fragment) {
        mHost = fragment;
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE_UNSEARCHABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        initPreferences(screen);
        refreshUi();
        mInitialLaunch = true;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        if (!mInitialLaunch) {
            refreshUi();
        }
    }

    /**
     * Called when the apps page pauses.
     */
    @OnLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    public void onPause() {
        mInitialLaunch = false;
    }

    /**
     * Reloads the recent apps and the installed app count, then updates the screen.
     *
     * The recent apps (usage stats query, plus the label and icon of every candidate app) are
     * loaded on a background thread: done on the main thread, as before, they held up
     * Settings > Apps for ~2 s on slow devices, since every label and icon means opening that
     * app's APK resources. The preferences are updated on the main thread once loaded.
     */
    @VisibleForTesting
    void refreshUi() {
        loadAllAppsCount();
        final int generation = ++mLoadGeneration;
        ThreadUtils.postOnBackgroundThread(() -> {
            final List<RecentAppStatsMixin.UsageStatsWrapper> recentApps = loadRecentApps();
            final Map<String, Drawable> icons = preloadRecentAppIcons(recentApps);
            ThreadUtils.postOnMainThread(() -> {
                if (generation != mLoadGeneration) {
                    return;
                }
                mRecentApps = recentApps;
                applyRecentApps(icons);
            });
        });
    }

    /**
     * Shows the recent apps (or the "App info" entry when there are none) on the screen.
     *
     * @param icons badged icons per preference key, preloaded off the main thread
     */
    private void applyRecentApps(Map<String, Drawable> icons) {
        if (mRecentAppsCategory == null) {
            return;
        }
        // Rows can still appear or go above what is visible. A list that wasn't scrolled has to
        // stay at its top then, instead of holding on to the row that was the first one.
        final RecyclerView list = mHost instanceof PreferenceFragmentCompat fragment
                ? fragment.getListView() : null;
        if (list != null && !list.canScrollVertically(-1)) {
            list.post(() -> list.scrollToPosition(0));
        }
        if (!mRecentApps.isEmpty()) {
            displayRecentApps(icons);
            mAllAppsInfoPref.setVisible(false);
            mRecentAppsCategory.setVisible(true);
            mGeneralCategory.setVisible(true);
            mSeeAllPref.setVisible(true);
        } else {
            mAllAppsInfoPref.setVisible(true);
            mRecentAppsCategory.setVisible(false);
            mGeneralCategory.setVisible(false);
            mSeeAllPref.setVisible(false);
        }
        updateAppsCountText();
    }

    /**
     * Loads the app entries (label included) and badged icons of the recent apps.
     * Must run off the main thread.
     *
     * @param recentApps the recent apps to show
     * @return badged icon per preference key (package name + user id)
     */
    private Map<String, Drawable> preloadRecentAppIcons(
            List<RecentAppStatsMixin.UsageStatsWrapper> recentApps) {
        final Map<String, Drawable> icons = new ArrayMap<>();
        for (RecentAppStatsMixin.UsageStatsWrapper statsWrapper : recentApps) {
            final String pkgName = statsWrapper.mUsageStats.getPackageName();
            final ApplicationsState.AppEntry appEntry =
                    mApplicationsState.getEntry(pkgName, statsWrapper.mUserId);
            if (appEntry != null) {
                icons.put(pkgName + statsWrapper.mUserId,
                        Utils.getBadgedIcon(mContext, appEntry.info));
            }
        }
        return icons;
    }

    @VisibleForTesting
    void loadAllAppsCount() {
        // Show total number of installed apps as See all's summary.
        new InstalledAppCounter(mContext, InstalledAppCounter.IGNORE_INSTALL_REASON,
                mContext.getPackageManager()) {
            @Override
            protected void onCountComplete(int num) {
                mAppsCount = num;
                updateAppsCountText();
            }
        }.execute();
    }

    /**
     * Puts the installed app count in the "See all" title, or in the "App info" summary when
     * there are no recent apps. Does nothing until the count is known; called again once the
     * recent apps are loaded, as either can finish first.
     */
    private void updateAppsCountText() {
        if (mAppsCount < 0 || mSeeAllPref == null) {
            return;
        }
        if (!mRecentApps.isEmpty()) {
            mSeeAllPref.setTitle(StringUtil.getIcuPluralsString(mContext, mAppsCount,
                    R.string.see_all_apps_title));
        } else {
            mAllAppsInfoPref.setSummary(mContext.getString(R.string.apps_summary, mAppsCount));
        }
    }

    @VisibleForTesting
    List<RecentAppStatsMixin.UsageStatsWrapper> loadRecentApps() {
        final RecentAppStatsMixin recentAppStatsMixin = new RecentAppStatsMixin(mContext,
                SHOW_RECENT_APP_COUNT);
        recentAppStatsMixin.loadDisplayableRecentApps(SHOW_RECENT_APP_COUNT);
        return recentAppStatsMixin.mRecentApps;
    }

    private void initPreferences(PreferenceScreen screen) {
        mRecentAppsCategory = screen.findPreference(KEY_RECENT_APPS_CATEGORY);
        mGeneralCategory = screen.findPreference(KEY_GENERAL_CATEGORY);
        mAllAppsInfoPref = screen.findPreference(KEY_ALL_APP_INFO);
        mSeeAllPref = screen.findPreference(KEY_SEE_ALL);
        // Without recent apps (always the case with the battery saver) there is one entry instead.
        final boolean expectRecentApps =
                !mContext.getSystemService(PowerManager.class).isPowerSaveMode();
        if (expectRecentApps) {
            addPlaceholders();
        }
        mRecentAppsCategory.setVisible(expectRecentApps);
        mGeneralCategory.setVisible(expectRecentApps);
        mAllAppsInfoPref.setVisible(!expectRecentApps);
        mSeeAllPref.setVisible(expectRecentApps);

        // "See all apps" / "All apps" name the ManageApplications fragment, which, when the app
        // list is an SPA page, only opens SpaActivity and finishes its SubSettings activity: two
        // activity launches and transitions for one page. Open the SPA page directly instead.
        final String spaDestination = ManageApplicationsUtil.getSpaDestination(mContext,
                ManageApplications.LIST_TYPE_MAIN);
        if (spaDestination != null) {
            final Preference.OnPreferenceClickListener openSpaPage = preference -> {
                final Context activity = mHost != null ? mHost.getActivity() : null;
                if (activity == null) {
                    return false; // fall back to the fragment launch
                }
                SpaActivity.startSpaActivity(activity, spaDestination);
                return true;
            };
            mSeeAllPref.setOnPreferenceClickListener(openSpaPage);
            mAllAppsInfoPref.setOnPreferenceClickListener(openSpaPage);
        }
    }

    /**
     * Adds empty rows with the size of the recent apps, which take their place once loaded, so
     * that the page has its final layout from the beginning.
     */
    private void addPlaceholders() {
        final int size = mContext.getResources().getDimensionPixelSize(
                com.android.settingslib.widget.theme.R.dimen.secondary_app_icon_size);
        for (int i = 0; i < SHOW_RECENT_APP_COUNT; i++) {
            final String key = KEY_PLACEHOLDER + i;
            if (mRecentAppsCategory.findPreference(key) != null) {
                continue;
            }
            final GradientDrawable noIcon = new GradientDrawable();
            noIcon.setSize(size, size);
            final Preference pref = new AppPreference(mContext);
            pref.setKey(key);
            pref.setIcon(noIcon);
            pref.setTitle("\u00a0");
            pref.setSummary("\u00a0");
            pref.setOrder(i);
            pref.setSelectable(false);
            mRecentAppsCategory.addPreference(pref);
        }
    }

    /**
     * Binds the recent apps to preferences in the recent apps category.
     *
     * @param icons badged icons per preference key, preloaded off the main thread; a missing
     *              icon is loaded here as a fallback
     */
    private void displayRecentApps(Map<String, Drawable> icons) {
        if (mRecentAppsCategory != null) {
            final Map<String, Preference> existedAppPreferences = new ArrayMap<>();
            final int prefCount = mRecentAppsCategory.getPreferenceCount();
            for (int i = 0; i < prefCount; i++) {
                final Preference pref = mRecentAppsCategory.getPreference(i);
                final String key = pref.getKey();
                if (!TextUtils.equals(key, KEY_SEE_ALL)) {
                    existedAppPreferences.put(key, pref);
                }
            }

            int showAppsCount = 0;
            for (RecentAppStatsMixin.UsageStatsWrapper statsWrapper : mRecentApps) {
                final UsageStats stats = statsWrapper.mUsageStats;
                final String pkgName = statsWrapper.mUsageStats.getPackageName();
                final String key = pkgName + statsWrapper.mUserId;
                final ApplicationsState.AppEntry appEntry =
                        mApplicationsState.getEntry(pkgName, statsWrapper.mUserId);
                if (appEntry == null) {
                    continue;
                }

                boolean rebindPref = true;
                Preference pref = existedAppPreferences.remove(key);
                if (pref == null) {
                    pref = existedAppPreferences.remove(KEY_PLACEHOLDER + showAppsCount);
                }
                if (pref == null) {
                    pref = new AppPreference(mContext);
                    rebindPref = false;
                }

                pref.setKey(key);
                pref.setSelectable(true);
                pref.setTitle(appEntry.label);
                final Drawable icon = icons.get(key);
                pref.setIcon(icon != null ? icon : Utils.getBadgedIcon(mContext, appEntry.info));
                pref.setSummary(StringUtil.formatRelativeTime(mContext,
                        System.currentTimeMillis() - stats.getLastTimeUsed(), false,
                        RelativeDateTimeFormatter.Style.LONG));
                pref.setOrder(showAppsCount++);
                pref.setOnPreferenceClickListener(preference -> {
                    startAppInfoSettings(pkgName, appEntry.info.uid,
                            mHost, 1001 /*RequestCode*/, getMetricsCategory());
                    return true;
                });

                if (!rebindPref) {
                    mRecentAppsCategory.addPreference(pref);
                }
            }

            // Remove unused preferences from pref category.
            for (Preference unusedPref : existedAppPreferences.values()) {
                mRecentAppsCategory.removePreference(unusedPref);
            }
        }
    }
}
