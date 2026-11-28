/*
 * Copyright (C) 2026 RisingOS (revived) Android Project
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

package com.android.settings.fuelgauge;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnStart;
import com.android.settingslib.core.lifecycle.events.OnStop;

import lineageos.health.HealthInterface;
import lineageos.providers.LineageSettings;

/**
 * Toggle controller for manual hardware Bypass Charging in Battery Settings.
 *
 * <p>Routes through LineageOS {@link HealthInterface} so the setting stays kernel-agnostic,
 * respects SELinux Treble boundaries, and coordinates cleanly with Charging Control and GameSpace.
 */
public class BypassChargingPreferenceController extends TogglePreferenceController
        implements LifecycleObserver, OnStart, OnStop {

    public static final String BYPASS_CHARGING_ACTIVE_SETTING = "lineage_bypass_charging_active";

    private HealthInterface mHealthInterface;
    private Preference mPreference;
    private boolean mListening;

    private final ContentObserver mObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange, Uri uri) {
                    if (mPreference != null) {
                        updateState(mPreference);
                    }
                }
            };

    private final BroadcastReceiver mPowerReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (mPreference != null) {
                        updateState(mPreference);
                    }
                }
            };

    public BypassChargingPreferenceController(@NonNull Context context, @NonNull String key) {
        super(context, key);
        try {
            mHealthInterface = HealthInterface.getInstance(context);
        } catch (RuntimeException e) {
            // Lineage Health service not available on this device/kernel.
        }
    }

    @Override
    public int getAvailabilityStatus() {
        return mHealthInterface != null && mHealthInterface.isBypassChargingSupported()
                ? AVAILABLE
                : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    @Override
    public boolean isChecked() {
        return mHealthInterface != null && mHealthInterface.getBypassChargingEnabled();
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        if (mHealthInterface == null || !mHealthInterface.isBypassChargingSupported()) {
            return false;
        }
        final boolean updated = mHealthInterface.setBypassChargingEnabled(isChecked);
        if (updated && mPreference != null) {
            refreshSummary(mPreference);
        }
        return updated;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        refreshSummary(preference);
    }

    @Override
    public CharSequence getSummary() {
        if (isChecked()) {
            return mContext.getString(isPowerConnected()
                    ? R.string.bypass_charging_summary_active
                    : R.string.bypass_charging_summary_enabled_unplugged);
        }
        if (isPowerConnected() && isServiceBypassActive()) {
            return mContext.getString(R.string.bypass_charging_summary_active_external);
        }
        return mContext.getString(R.string.bypass_charging_summary);
    }

    @Override
    public void onStart() {
        if (mListening || !isAvailable()) {
            return;
        }
        mContext.getContentResolver().registerContentObserver(
                LineageSettings.System.getUriFor(
                        LineageSettings.System.CHARGING_CONTROL_BYPASS_ENABLED),
                false,
                mObserver);
        mContext.getContentResolver().registerContentObserver(
                Settings.Global.getUriFor(BYPASS_CHARGING_ACTIVE_SETTING),
                false,
                mObserver);
        final IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        mContext.registerReceiver(mPowerReceiver, filter);
        mListening = true;
        if (mPreference != null) {
            updateState(mPreference);
        }
    }

    @Override
    public void onStop() {
        if (!mListening) {
            return;
        }
        mContext.getContentResolver().unregisterContentObserver(mObserver);
        try {
            mContext.unregisterReceiver(mPowerReceiver);
        } catch (IllegalArgumentException ignored) {
            // Receiver was already unregistered.
        }
        mListening = false;
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_battery;
    }

    private boolean isServiceBypassActive() {
        return Settings.Global.getInt(
                mContext.getContentResolver(), BYPASS_CHARGING_ACTIVE_SETTING, 0) != 0;
    }

    private boolean isPowerConnected() {
        final Intent batteryStatus = mContext.registerReceiver(
                null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (batteryStatus == null) {
            return false;
        }
        return batteryStatus.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }
}
