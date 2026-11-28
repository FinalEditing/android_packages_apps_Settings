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

import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.MAX_PULSE_COUNT;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.MIN_PULSE_COUNT;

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

/** Slider controller for Flash pulse count (1..20 pulses per notification). */
public class FlashNotificationPulseCountController extends SliderPreferenceController
        implements DefaultLifecycleObserver {

    private final ContentResolver mContentResolver;
    @Nullable
    private SliderPreference mPreference;

    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange, @Nullable Uri uri) {
            if (mPreference != null) {
                updateState(mPreference);
            }
        }
    };

    public FlashNotificationPulseCountController(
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
        mPreference.setTickVisible(true);
        mPreference.setShowSliderValue(true);
        mPreference.setUpdatesContinuously(false);
        mPreference.setHapticFeedbackMode(SliderPreference.HAPTIC_FEEDBACK_MODE_ON_TICKS);
        mPreference.setLabelFormater(
                value -> mContext.getString(
                        R.string.flash_notification_pulse_count_label, Math.round(value)));
        updateState(mPreference);
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        mContentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.FLASH_NOTIFICATION_PULSE_COUNT),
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
        final int count = FlashNotificationCustomizationHelper.getPulseCount(mContentResolver);
        return count == 1
                ? mContext.getString(R.string.flash_notification_pulse_count_single)
                : mContext.getString(R.string.flash_notification_pulse_count_multiple, count);
    }

    @Override
    public int getSliderPosition() {
        return FlashNotificationCustomizationHelper.getPulseCount(mContentResolver);
    }

    @Override
    public boolean setSliderPosition(int position) {
        final boolean ok = FlashNotificationCustomizationHelper.setPulseCount(
                mContentResolver, position);
        if (mPreference != null) {
            mPreference.setSummary(getSummary());
        }
        return ok;
    }

    @Override
    public int getMax() {
        return MAX_PULSE_COUNT;
    }

    @Override
    public int getMin() {
        return MIN_PULSE_COUNT;
    }
}
