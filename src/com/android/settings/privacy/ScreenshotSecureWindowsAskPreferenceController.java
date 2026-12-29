/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.privacy;

import android.content.Context;

import com.android.settings.R;

import lineageos.providers.LineageSettings;

/** Switch that asks for the screen lock before a screenshot of a protected app is saved. */
public class ScreenshotSecureWindowsAskPreferenceController
        extends ScreenLockTogglePreferenceController {

    /**
     * @param context context
     * @param key key of the switch
     */
    public ScreenshotSecureWindowsAskPreferenceController(Context context, String key) {
        super(context, key, LineageSettings.Secure.SCREENSHOT_SECURE_WINDOWS_ASK);
    }

    /** @return whether these screenshots are switched on at all */
    @Override
    protected boolean isUsable() {
        return isOn(LineageSettings.Secure.SCREENSHOT_SECURE_WINDOWS);
    }

    /** @return what the switch does */
    @Override
    public CharSequence getSummary() {
        return mContext.getText(R.string.screenshot_secure_windows_ask_summary);
    }
}
