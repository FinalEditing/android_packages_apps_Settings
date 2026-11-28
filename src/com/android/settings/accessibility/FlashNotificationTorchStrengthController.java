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

import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.MAX_TORCH_STRENGTH_PERCENT;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.MIN_TORCH_STRENGTH_PERCENT;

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
 * Slider controller for Flashlight strength (1..100%). Always visible on all devices; maps to
 * native Camera2 torch strength levels when supported and degrades cleanly on fixed-level HALs.
 */
public class FlashNotificationTorchStrengthController extends SliderPreferenceController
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

    public FlashNotificationTorchStrengthController(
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
        mPreference.setLabelFormater(
                value -> mContext.getString(
                        R.string.flash_notification_torch_strength_label, Math.round(value)));
        updateState(mPreference);
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        mContentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.FLASH_NOTIFICATION_TORCH_STRENGTH),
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
        final int percent = FlashNotificationCustomizationHelper.getTorchStrengthPercent(
                mContentResolver);
        if (!FlashNotificationsUtil.isTorchAvailable(mContext)) {
            return mContext.getString(
                    R.string.flash_notification_torch_strength_summary_no_torch, percent);
        }
        final int maxLevel = FlashNotificationCustomizationHelper.getMaxTorchStrengthLevel(
                mContext);
        if (maxLevel > 1) {
            final int level = FlashNotificationCustomizationHelper.percentToHardwareLevel(
                    percent, maxLevel);
            return mContext.getString(
                    R.string.flash_notification_torch_strength_summary_level,
                    percent, level, maxLevel);
        }
        return mContext.getString(
                R.string.flash_notification_torch_strength_summary_fixed, percent);
    }

    @Override
    public int getSliderPosition() {
        return FlashNotificationCustomizationHelper.getTorchStrengthPercent(mContentResolver);
    }

    @Override
    public boolean setSliderPosition(int position) {
        final boolean ok = FlashNotificationCustomizationHelper.setTorchStrengthPercent(
                mContentResolver, position);
        if (mPreference != null) {
            mPreference.setSummary(getSummary());
        }
        return ok;
    }

    @Override
    public int getMax() {
        return MAX_TORCH_STRENGTH_PERCENT;
    }

    @Override
    public int getMin() {
        return MIN_TORCH_STRENGTH_PERCENT;
    }
}
