/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;
import android.os.SystemProperties;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.SliderPreferenceController;
import com.android.settingslib.widget.SliderPreference;

/**
 * Slider that chooses between a long battery life and speed in five steps. The power service of
 * the device follows the property that this sets, and only devices whose service does that have it.
 */
public class PerformanceLevelPreferenceController extends SliderPreferenceController
        implements DefaultLifecycleObserver {

    private static final String PROPERTY = "persist.sys.performance_level";
    private static final int BALANCED = 2;
    /** What each step means, from the one that saves the most to the fastest. */
    private static final int[] SUMMARIES = {
            R.string.performance_level_0,
            R.string.performance_level_1,
            R.string.performance_level_2,
            R.string.performance_level_3,
            R.string.performance_level_4,
    };

    private final PowerManager mPowerManager;
    private final BroadcastReceiver mBatterySaverReceiver = new BroadcastReceiver() {
        /** The battery saver was switched on or off: the text says so. */
        @Override
        public void onReceive(Context context, Intent intent) {
            if (mPreference != null) updateState(mPreference);
        }
    };
    private SliderPreference mPreference;

    /**
     * @param context context
     * @param key key of the slider
     */
    public PerformanceLevelPreferenceController(@NonNull Context context, @NonNull String key) {
        super(context, key);
        mPowerManager = context.getSystemService(PowerManager.class);
    }

    /** @return whether the device has a power service that follows the slider */
    @Override
    public int getAvailabilityStatus() {
        return SystemProperties.get(PROPERTY).isEmpty() ? UNSUPPORTED_ON_DEVICE : AVAILABLE;
    }

    /** @param screen the page with the slider */
    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
        if (mPreference == null) return;
        mPreference.setUpdatesContinuously(false);
        mPreference.setMin(getMin());
        mPreference.setMax(getMax());
        mPreference.setSliderIncrement(1);
        mPreference.setTickVisible(true);
    }

    /** Follows the battery saver while the page is open. @param owner the page */
    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        mContext.registerReceiver(mBatterySaverReceiver,
                new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
    }

    /** Stops following the battery saver. @param owner the page */
    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        mContext.unregisterReceiver(mBatterySaverReceiver);
    }

    /** @param preference the slider, gets position and text */
    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        final CharSequence summary = getSummary();
        preference.setSummary(summary);
        ((SliderPreference) preference).setSliderStateDescription(summary);
    }

    /** @return what the step means, or that the battery saver decides at the moment */
    @Override
    public CharSequence getSummary() {
        if (mPowerManager.isPowerSaveMode()) {
            return mContext.getString(R.string.performance_level_battery_saver,
                    mContext.getString(R.string.battery_saver));
        }
        return mContext.getText(SUMMARIES[getSliderPosition()]);
    }

    /** @return the step that is set */
    @Override
    public int getSliderPosition() {
        final int step = SystemProperties.getInt(PROPERTY, BALANCED);
        return step < getMin() || step > getMax() ? BALANCED : step;
    }

    /**
     * @param position the new step
     * @return whether it was stored
     */
    @Override
    public boolean setSliderPosition(int position) {
        if (position < getMin() || position > getMax()) return false;
        SystemProperties.set(PROPERTY, Integer.toString(position));
        if (mPreference != null) {
            final CharSequence summary = getSummary();
            mPreference.setSummary(summary);
            mPreference.setSliderStateDescription(summary);
        }
        return true;
    }

    /** @return the fastest step */
    @Override
    public int getMax() {
        return SUMMARIES.length - 1;
    }

    /** @return the step that saves the most */
    @Override
    public int getMin() {
        return 0;
    }

    /** @return the entry of the main page it belongs to */
    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_battery;
    }
}
