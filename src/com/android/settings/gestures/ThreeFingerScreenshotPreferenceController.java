/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.gestures;

import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * Switch for the three-finger swipe screenshot gesture (Settings > System > Gestures). The
 * window manager policy (PhoneWindowManager) watches the same Settings.Secure key.
 */
public class ThreeFingerScreenshotPreferenceController extends TogglePreferenceController {

    /** Settings.Secure key, 1 = on; must match PhoneWindowManager.THREE_FINGER_SCREENSHOT. */
    static final String SETTING_KEY = "three_finger_screenshot";

    /**
     * Creates the controller.
     *
     * @param context settings context
     * @param key the preference key from gestures.xml
     */
    public ThreeFingerScreenshotPreferenceController(Context context, String key) {
        super(context, key);
    }

    /**
     * Reads the switch state.
     *
     * @return true when the gesture is on (off by default)
     */
    @Override
    public boolean isChecked() {
        return Settings.Secure.getInt(mContext.getContentResolver(), SETTING_KEY, 0) == 1;
    }

    /**
     * Turns the gesture on or off.
     *
     * @param isChecked the new switch state
     * @return true if the setting was written
     */
    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putInt(mContext.getContentResolver(), SETTING_KEY,
                isChecked ? 1 : 0);
    }

    /**
     * The gesture needs a touchscreen.
     *
     * @return AVAILABLE on touchscreen devices, UNSUPPORTED_ON_DEVICE otherwise
     */
    @Override
    public int getAvailabilityStatus() {
        return mContext.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    /**
     * Menu entry to highlight when the switch is opened from a slice or search.
     *
     * @return the System menu key
     */
    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
