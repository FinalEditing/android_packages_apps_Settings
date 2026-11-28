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

/** Displays negotiated USB Power Delivery (PD / PPS) voltage and current contract. */
public class BatteryPdContractPreferenceController extends BaseBatteryTelemetryController {

    public BatteryPdContractPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.isPowerConnected
                && snapshot.pdActive > 0
                && (snapshot.pdVoltageMaxUv > 0 || snapshot.pdCurrentMaxUa > 0);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (!shouldShow(snapshot)) {
            return null;
        }
        final String protocol = snapshot.pdActive == 2 ? "USB-PD PPS" : "USB-PD";
        final StringBuilder sb = new StringBuilder(protocol);

        if (snapshot.pdVoltageMaxUv > 0) {
            final double vMax = snapshot.pdVoltageMaxUv / 1_000_000.0;
            if (snapshot.pdVoltageMinUv > 0 && snapshot.pdVoltageMinUv < snapshot.pdVoltageMaxUv) {
                final double vMin = snapshot.pdVoltageMinUv / 1_000_000.0;
                sb.append(String.format(Locale.getDefault(), " • %.1f–%.1f V", vMin, vMax));
            } else {
                sb.append(String.format(Locale.getDefault(), " • %.1f V", vMax));
            }
        }

        if (snapshot.pdCurrentMaxUa > 0) {
            final double iMax = snapshot.pdCurrentMaxUa / 1_000_000.0;
            sb.append(String.format(Locale.getDefault(), " / %.2f A", iMax));
            if (snapshot.pdVoltageMaxUv > 0) {
                final double maxWatts = (snapshot.pdVoltageMaxUv / 1_000_000.0) * iMax;
                sb.append(mContext.getString(
                        R.string.battery_info_pd_max_watts_suffix,
                        String.format(Locale.getDefault(), "%.0f W", maxWatts)));
            }
        }
        return sb.toString();
    }
}
