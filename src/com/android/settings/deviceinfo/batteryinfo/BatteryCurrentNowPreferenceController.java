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

package com.android.settings.deviceinfo.batteryinfo;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

import java.util.Locale;

/**
 * Displays live signed instantaneous battery current in mA:
 * positive (+) when charging into the battery, negative (-) when discharging.
 */
public class BatteryCurrentNowPreferenceController extends BaseBatteryTelemetryController {

    public BatteryCurrentNowPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.currentNowUa != BatteryHardwareReader.INVALID_LONG;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.currentNowUa == BatteryHardwareReader.INVALID_LONG) {
            return null;
        }
        final long ma = Math.round(snapshot.currentNowUa / 1000.0);
        final String signedMa = formatSignedMa(ma);
        if (snapshot.bypassActive) {
            return mContext.getString(R.string.battery_info_flow_summary,
                    signedMa, mContext.getString(R.string.battery_info_flow_bypass));
        }
        if (ma > 0) {
            return mContext.getString(R.string.battery_info_flow_summary,
                    signedMa, mContext.getString(R.string.battery_info_flow_charging));
        }
        if (ma < 0) {
            return mContext.getString(R.string.battery_info_flow_summary,
                    signedMa, mContext.getString(R.string.battery_info_flow_discharging));
        }
        return signedMa;
    }

    @NonNull
    static String formatSignedMa(long ma) {
        if (ma > 0) {
            return String.format(Locale.getDefault(), "+%,d mA", ma);
        } else if (ma < 0) {
            return String.format(Locale.getDefault(), "-%,d mA", Math.abs(ma));
        }
        return String.format(Locale.getDefault(), "%d mA", 0);
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getText(R.string.battery_cycle_count_not_available);
    }
}
