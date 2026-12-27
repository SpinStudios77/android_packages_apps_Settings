/*
 * Copyright (C) 2026 SpinStudios77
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

package com.android.settings.development;

import android.content.Context;
import android.content.DialogInterface;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.View;
import android.widget.EditText;
import android.widget.SeekBar;

import com.android.settings.R;
import com.android.settingslib.CustomDialogPreferenceCompat;

import java.util.Locale;

/**
 * Chooses the scale of animations: with a slider in steps of 0.01 up to 2, or typed in up to 10.
 */
public class AnimationScalePreference extends CustomDialogPreferenceCompat {

    /** Largest scale that can be typed in. */
    static final float MAX_SCALE = 10f;
    private static final int STEPS_PER_UNIT = 100;
    private static final int SLIDER_MAX = 2 * STEPS_PER_UNIT;

    private float mScale = 1f;
    private EditText mNumber;
    private SeekBar mSlider;
    private boolean mUpdating;

    /**
     * Creates the preference from XML.
     *
     * @param context the context
     * @param attrs the attributes
     */
    public AnimationScalePreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setDialogLayoutResource(R.layout.preference_dialog_animation_scale);
        setDialogTitle(getTitle());
        setPositiveButtonText(android.R.string.ok);
        setNegativeButtonText(android.R.string.cancel);
    }

    /**
     * Shows a scale.
     *
     * @param scale the scale in use
     * @param off text for a scale of 0
     */
    public void setScale(float scale, CharSequence off) {
        mScale = scale;
        setSummary(scale == 0f ? off : format(scale) + "x");
    }

    /**
     * Writes a scale without needless zeros.
     *
     * @param scale the scale
     * @return for example 0.66, 1 or 1.5, always with a point, as the number field needs it
     */
    static String format(float scale) {
        String s = String.format(Locale.ROOT, "%.2f", scale);
        return s.replaceAll("\\.?0+$", "").isEmpty() ? "0" : s.contains(".")
                ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
    }

    /**
     * Reads what was typed in.
     *
     * @param text the text
     * @return the scale from 0 to {@link #MAX_SCALE}, or -1 if it isn't a number
     */
    static float parse(CharSequence text) {
        try {
            float scale = Float.parseFloat(text.toString().trim().replace(',', '.'));
            return scale >= 0f ? Math.min(scale, MAX_SCALE) : -1f;
        } catch (NumberFormatException e) {
            return -1f;
        }
    }

    @Override
    protected void onBindDialogView(View view) {
        super.onBindDialogView(view);
        mNumber = view.findViewById(R.id.animation_scale_number);
        mSlider = view.findViewById(R.id.animation_scale_slider);
        mSlider.setMax(SLIDER_MAX);
        mNumber.setText(format(mScale));
        mNumber.setSelection(mNumber.length());
        mSlider.setProgress(Math.min(SLIDER_MAX, Math.round(mScale * STEPS_PER_UNIT)));

        mSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                mUpdating = true;
                mNumber.setText(format((float) progress / STEPS_PER_UNIT));
                mNumber.setSelection(mNumber.length());
                mUpdating = false;
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        mNumber.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                float scale = parse(s);
                if (!mUpdating && scale >= 0f) {
                    mSlider.setProgress(Math.min(SLIDER_MAX, Math.round(scale * STEPS_PER_UNIT)));
                }
            }
        });
    }

    @Override
    protected void onClick(DialogInterface dialog, int which) {
        super.onClick(dialog, which);
        if (which != DialogInterface.BUTTON_POSITIVE || mNumber == null) return;
        float scale = parse(mNumber.getText());
        if (scale >= 0f) {
            callChangeListener(format(scale));
        }
    }
}
