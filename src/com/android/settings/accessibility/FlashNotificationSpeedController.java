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

import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.SPEED_CUSTOM;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/**
 * ListPreference controller for Flash speed presets (Very slow .. Very fast + Custom).
 * Selecting a preset synchronizes on/off durations and frequency; selecting Custom opens the
 * exact custom values dialog.
 */
public class FlashNotificationSpeedController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener, DefaultLifecycleObserver {

    private final ContentResolver mContentResolver;
    @Nullable
    private ListPreference mPreference;
    @Nullable
    private Fragment mHostFragment;

    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange, @Nullable Uri uri) {
            if (mPreference != null) {
                updateState(mPreference);
            }
        }
    };

    public FlashNotificationSpeedController(
            @NonNull Context context, @NonNull String preferenceKey) {
        super(context, preferenceKey);
        mContentResolver = context.getContentResolver();
    }

    public void setHostFragment(@Nullable Fragment hostFragment) {
        mHostFragment = hostFragment;
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
        updateState(mPreference);
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        mContentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.FLASH_NOTIFICATION_SPEED_PRESET),
                false, mObserver);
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
        if (!(preference instanceof ListPreference listPref)) {
            return;
        }
        final int preset = FlashNotificationCustomizationHelper.getSpeedPreset(mContentResolver);
        listPref.setValue(String.valueOf(preset));
        listPref.setSummary(getSummary());
    }

    @Override
    public CharSequence getSummary() {
        final int preset = FlashNotificationCustomizationHelper.getSpeedPreset(mContentResolver);
        final int onMs = FlashNotificationCustomizationHelper.getOnDurationMs(mContentResolver);
        final int offMs = FlashNotificationCustomizationHelper.getOffDurationMs(mContentResolver);
        return mContext.getString(
                R.string.flash_notification_speed_summary_format,
                FlashNotificationCustomizationHelper.getSpeedLabel(mContext, preset),
                onMs, offMs);
    }

    @Override
    public boolean onPreferenceChange(@NonNull Preference preference, Object newValue) {
        try {
            final int preset = Integer.parseInt(String.valueOf(newValue));
            FlashNotificationCustomizationHelper.applySpeedPreset(mContentResolver, preset);
            updateState(preference);
            if (preset == SPEED_CUSTOM) {
                final Context dialogContext = mHostFragment != null && mHostFragment.getContext() != null
                        ? mHostFragment.getContext()
                        : mContext;
                FlashNotificationCustomValuesController.showCustomValuesDialog(dialogContext);
            }
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }
}
