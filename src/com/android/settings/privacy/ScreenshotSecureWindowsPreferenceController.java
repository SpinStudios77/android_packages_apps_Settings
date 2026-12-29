/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.privacy;

import android.app.KeyguardManager;
import android.content.Context;

import com.android.settings.R;

import lineageos.providers.LineageSettings;

/** Switch that lets the user's own screenshots show windows that forbid them. */
public class ScreenshotSecureWindowsPreferenceController
        extends ScreenLockTogglePreferenceController {

    /**
     * @param context context
     * @param key key of the switch
     */
    public ScreenshotSecureWindowsPreferenceController(Context context, String key) {
        super(context, key, LineageSettings.Secure.SCREENSHOT_SECURE_WINDOWS);
    }

    /** @return what the switch does, or that a screen lock is missing */
    @Override
    public CharSequence getSummary() {
        return mContext.getText(mContext.getSystemService(KeyguardManager.class).isDeviceSecure()
                ? R.string.screenshot_secure_windows_summary
                : R.string.disabled_because_no_backup_security);
    }
}
