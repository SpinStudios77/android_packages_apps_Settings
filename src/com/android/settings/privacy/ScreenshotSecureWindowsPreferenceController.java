/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.privacy;

import android.content.Context;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

import lineageos.providers.LineageSettings;

/** Switch that lets the user's own screenshots show windows that forbid them. */
public class ScreenshotSecureWindowsPreferenceController extends TogglePreferenceController {

    /**
     * @param context context
     * @param key key of the switch
     */
    public ScreenshotSecureWindowsPreferenceController(Context context, String key) {
        super(context, key);
    }

    /** @return whether it is switched on */
    @Override
    public boolean isChecked() {
        return LineageSettings.Secure.getInt(mContext.getContentResolver(),
                LineageSettings.Secure.SCREENSHOT_SECURE_WINDOWS, 0) == 1;
    }

    /**
     * @param isChecked on or off
     * @return true if it was stored
     */
    @Override
    public boolean setChecked(boolean isChecked) {
        return LineageSettings.Secure.putInt(mContext.getContentResolver(),
                LineageSettings.Secure.SCREENSHOT_SECURE_WINDOWS, isChecked ? 1 : 0);
    }

    /** @return always there */
    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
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
