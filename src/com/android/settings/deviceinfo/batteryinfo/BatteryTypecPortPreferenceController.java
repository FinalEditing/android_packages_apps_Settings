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
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

import java.util.ArrayList;
import java.util.List;

/** Displays live USB Type-C port mode, CC plug orientation, and moisture/connector health. */
public class BatteryTypecPortPreferenceController extends BaseBatteryTelemetryController {

    public BatteryTypecPortPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return !TextUtils.isEmpty(snapshot.typecMode)
                || snapshot.typecCcOrientation > 0
                || !TextUtils.isEmpty(snapshot.connectorHealth)
                || snapshot.moistureDetected != BatteryHardwareReader.INVALID_INT;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        final List<String> parts = new ArrayList<>();
        if (!TextUtils.isEmpty(snapshot.typecMode)
                && !"Nothing attached".equalsIgnoreCase(snapshot.typecMode)) {
            parts.add(snapshot.typecMode);
        } else if (!snapshot.isPowerConnected) {
            parts.add(mContext.getString(R.string.battery_info_typec_unattached));
        }

        if (snapshot.typecCcOrientation == 1) {
            parts.add("CC1");
        } else if (snapshot.typecCcOrientation == 2) {
            parts.add("CC2");
        }

        if (snapshot.moistureDetected > 0) {
            parts.add(mContext.getString(R.string.battery_info_moisture_detected));
        } else if (snapshot.moistureDetected == 0) {
            parts.add(mContext.getString(R.string.battery_info_moisture_dry));
        }

        if (!TextUtils.isEmpty(snapshot.connectorHealth)
                && !"Unknown".equalsIgnoreCase(snapshot.connectorHealth)) {
            parts.add(snapshot.connectorHealth);
        }

        return parts.isEmpty() ? null : TextUtils.join(" • ", parts);
    }
}
