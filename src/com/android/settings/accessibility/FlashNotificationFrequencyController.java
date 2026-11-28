/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.settings.accessibility;

import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.FREQUENCY_MAX_POS;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.FREQUENCY_MIN_POS;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.SliderPreferenceController;
import com.android.settingslib.widget.SliderPreference;

/**
 * Slider controller for Flash frequency (0.25..10.00 pulses/sec), bi-directionally synchronized
 * with Flash on/off durations and Flash speed preset.
 */
public class FlashNotificationFrequencyController extends SliderPreferenceController
        implements DefaultLifecycleObserver {

    private final ContentResolver mContentResolver;
    @Nullable
    private SliderPreference mPreference;
    private boolean mUpdatingFromSelf = false;

    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange, @Nullable Uri uri) {
            if (!mUpdatingFromSelf && mPreference != null) {
                updateState(mPreference);
            }
        }
    };

    public FlashNotificationFrequencyController(
            @NonNull Context context, @NonNull String preferenceKey) {
        super(context, preferenceKey);
        mContentResolver = context.getContentResolver();
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
        if (mPreference == null) {
            return;
        }
        mPreference.setMax(getMax());
        mPreference.setMin(getMin());
        mPreference.setSliderIncrement(1);
        mPreference.setTickVisible(false);
        mPreference.setShowSliderValue(true);
        mPreference.setUpdatesContinuously(false);
        mPreference.setHapticFeedbackMode(SliderPreference.HAPTIC_FEEDBACK_MODE_ON_ENDS);
        mPreference.setLabelFormater(value -> {
            final float freq = FlashNotificationCustomizationHelper.sliderPosToFrequency(
                    Math.round(value));
            return mContext.getString(R.string.flash_notification_frequency_label, freq);
        });
        updateState(mPreference);
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        mContentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.FLASH_NOTIFICATION_ON_DURATION_MS),
                false, mObserver);
        mContentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.FLASH_NOTIFICATION_OFF_DURATION_MS),
                false, mObserver);
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        mContentResolver.unregisterContentObserver(mObserver);
    }

    @Override
    public void updateState(@Nullable Preference preference) {
        super.updateState(preference);
        if (preference != null) {
            preference.setSummary(getSummary());
        }
    }

    @Override
    public CharSequence getSummary() {
        final float freq = FlashNotificationCustomizationHelper.getFrequency(mContentResolver);
        return mContext.getString(R.string.flash_notification_frequency_summary, freq);
    }

    @Override
    public int getSliderPosition() {
        final float freq = FlashNotificationCustomizationHelper.getFrequency(mContentResolver);
        return FlashNotificationCustomizationHelper.frequencyToSliderPos(freq);
    }

    @Override
    public boolean setSliderPosition(int position) {
        mUpdatingFromSelf = true;
        try {
            final float targetFreq =
                    FlashNotificationCustomizationHelper.sliderPosToFrequency(position);
            FlashNotificationCustomizationHelper.applyFrequency(
                    mContentResolver, targetFreq, /* snapToSliderStep= */ true);
        } finally {
            mUpdatingFromSelf = false;
        }
        if (mPreference != null) {
            mPreference.setSummary(getSummary());
        }
        return true;
    }

    @Override
    public int getMax() {
        return FREQUENCY_MAX_POS;
    }

    @Override
    public int getMin() {
        return FREQUENCY_MIN_POS;
    }
}
