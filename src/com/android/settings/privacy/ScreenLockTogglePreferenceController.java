/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.privacy;

import android.app.KeyguardManager;
import android.content.Context;
import android.database.ContentObserver;
import android.hardware.biometrics.BiometricManager.Authenticators;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnStart;
import com.android.settingslib.core.lifecycle.events.OnStop;

import lineageos.providers.LineageSettings;

/**
 * A switch in LineageSettings.Secure that only changes after the user has entered their PIN,
 * pattern or password. Without a screen lock it is off and can't be used.
 */
public abstract class ScreenLockTogglePreferenceController extends TogglePreferenceController
        implements LifecycleObserver, OnStart, OnStop {

    private final String mSetting;
    private final KeyguardManager mKeyguardManager;
    private final ContentObserver mObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange) {
                    if (mPreference != null) updateState(mPreference);
                }
            };
    private Preference mPreference;

    /**
     * @param context context
     * @param key key of the switch
     * @param setting name of the setting
     */
    protected ScreenLockTogglePreferenceController(Context context, String key, String setting) {
        super(context, key);
        mSetting = setting;
        mKeyguardManager = context.getSystemService(KeyguardManager.class);
    }

    /**
     * @param setting name of a setting
     * @return whether it is on and there is a screen lock
     */
    protected final boolean isOn(String setting) {
        return mKeyguardManager.isDeviceSecure()
                && LineageSettings.Secure.getInt(mContext.getContentResolver(), setting, 0) == 1;
    }

    /** @return whether the switch can be used at the moment, apart from the screen lock */
    protected boolean isUsable() {
        return true;
    }

    /** @return whether it is switched on */
    @Override
    public final boolean isChecked() {
        return isOn(mSetting);
    }

    /**
     * Asks for the screen lock. The switch moves when it was right.
     *
     * @param isChecked on or off
     * @return always false, because nothing has changed yet
     */
    @Override
    public final boolean setChecked(boolean isChecked) {
        new BiometricPrompt.Builder(mContext)
                .setTitle(mContext.getText(R.string.screenshot_secure_windows_title))
                .setUseDefaultSubtitle()
                .setAllowedAuthenticators(Authenticators.DEVICE_CREDENTIAL)
                .build()
                .authenticate(new CancellationSignal(), mContext.getMainExecutor(),
                        new BiometricPrompt.AuthenticationCallback() {
                            @Override
                            public void onAuthenticationSucceeded(
                                    BiometricPrompt.AuthenticationResult result) {
                                LineageSettings.Secure.putInt(mContext.getContentResolver(),
                                        mSetting, isChecked ? 1 : 0);
                            }
                        });
        return false;
    }

    /** @return whether it can be used */
    @Override
    public final int getAvailabilityStatus() {
        return mKeyguardManager.isDeviceSecure() && isUsable()
                ? AVAILABLE : DISABLED_DEPENDENT_SETTING;
    }

    /** @param screen the page with the switch */
    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    /** @param preference the switch */
    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        preference.setEnabled(getAvailabilityStatus() == AVAILABLE);
        preference.setSummary(getSummary());
    }

    /** Follows the settings: the other switch, or this page after the phone was turned. */
    @Override
    public void onStart() {
        for (String setting : new String[] {LineageSettings.Secure.SCREENSHOT_SECURE_WINDOWS,
                LineageSettings.Secure.SCREENSHOT_SECURE_WINDOWS_ASK}) {
            mContext.getContentResolver().registerContentObserver(
                    LineageSettings.Secure.getUriFor(setting), false, mObserver);
        }
    }

    /** Stops following the settings. */
    @Override
    public void onStop() {
        mContext.getContentResolver().unregisterContentObserver(mObserver);
    }

    /** Not for other apps: a slice could switch it on. @return false */
    @Override
    public boolean isSliceable() {
        return false;
    }

    /** @return the entry of the main page it belongs to */
    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_privacy;
    }
}
