/*
 * Copyright (C) 2024 Paranoid Android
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
 * Displays live battery temperature in Celsius with thermal state classification.
 */
public class BatteryTemperaturePreferenceController extends BaseBatteryTelemetryController {

    private static final float COLD_THRESHOLD_CELSIUS = 10f;
    private static final float WARM_THRESHOLD_CELSIUS = 40f;
    private static final float HOT_THRESHOLD_CELSIUS = 45f;

    public BatteryTemperaturePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.temperatureTenthsC == BatteryHardwareReader.INVALID_INT) {
            return null;
        }
        final float tempC = snapshot.temperatureTenthsC / 10f;
        final String formattedTemp = String.format(Locale.getDefault(), "%.1f °C", tempC);
        final int statusRes;
        if (tempC < COLD_THRESHOLD_CELSIUS) {
            statusRes = R.string.battery_temperature_cold;
        } else if (tempC > HOT_THRESHOLD_CELSIUS) {
            statusRes = R.string.battery_temperature_hot;
        } else if (tempC >= WARM_THRESHOLD_CELSIUS) {
            statusRes = R.string.battery_temperature_warm;
        } else {
            statusRes = R.string.battery_temperature_normal;
        }
        return mContext.getString(R.string.battery_temperature_summary,
                mContext.getString(statusRes), formattedTemp);
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getText(R.string.battery_temperature_not_available);
    }
}
