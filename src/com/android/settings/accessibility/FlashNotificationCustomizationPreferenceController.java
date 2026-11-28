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

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.FeatureFlagUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;

/**
 * Controller for the "Flash notification customization" entry shown directly below
 * "Flash notifications" in Settings -> Notifications (and inside Flash notifications settings).
 *
 * <p>Dynamically visible on all devices whenever Flash notifications is enabled (Camera flash,
 * Screen flash, or both), and hidden automatically when Flash notifications is disabled.
 */
public class FlashNotificationCustomizationPreferenceController extends BasePreferenceController
        implements DefaultLifecycleObserver {

    private final ContentResolver mContentResolver;
    @Nullable
    private Preference mPreference;

    @VisibleForTesting
    final ContentObserver mContentObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange, @Nullable Uri uri) {
            if (mPreference != null) {
                updateState(mPreference);
            }
        }
    };

    public FlashNotificationCustomizationPreferenceController(
            @NonNull Context context, @NonNull String preferenceKey) {
        super(context, preferenceKey);
        mContentResolver = context.getContentResolver();
    }

    @Override
    public int getAvailabilityStatus() {
        final boolean isFeatureOn = FeatureFlagUtils.isEnabled(
                mContext, FeatureFlagUtils.SETTINGS_FLASH_NOTIFICATIONS);
        return isFeatureOn ? AVAILABLE : CONDITIONALLY_UNAVAILABLE;
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
        updateState(mPreference);
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        registerObservers();
        if (mPreference != null) {
            updateState(mPreference);
        }
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        mContentResolver.unregisterContentObserver(mContentObserver);
    }

    @Override
    public void updateState(@Nullable Preference preference) {
        super.updateState(preference);
        if (preference == null) {
            return;
        }
        final boolean enabled = FlashNotificationCustomizationHelper
                .isCustomizationAvailable(mContext);
        preference.setVisible(enabled);
        if (enabled) {
            preference.setSummary(getSummary());
        }
    }

    @Override
    public CharSequence getSummary() {
        return FlashNotificationCustomizationHelper.buildEntrySummary(mContext);
    }

    private void registerObservers() {
        final String[] keys = {
                Settings.System.CAMERA_FLASH_NOTIFICATION,
                Settings.System.SCREEN_FLASH_NOTIFICATION,
                Settings.System.FLASH_NOTIFICATION_PULSE_COUNT,
                Settings.System.FLASH_NOTIFICATION_SPEED_PRESET,
                Settings.System.FLASH_NOTIFICATION_ON_DURATION_MS,
                Settings.System.FLASH_NOTIFICATION_OFF_DURATION_MS,
                Settings.System.FLASH_NOTIFICATION_TORCH_STRENGTH,
                Settings.System.FLASH_NOTIFICATION_CALL_ALARM_SPEED,
        };
        for (String key : keys) {
            mContentResolver.registerContentObserver(
                    Settings.System.getUriFor(key), false, mContentObserver);
        }
    }
}
