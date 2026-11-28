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

/** Displays hardware charging safety protections (JEITA, step charging, FFC, termination current). */
public class BatteryChargingProtectionPreferenceController extends BaseBatteryTelemetryController {

    public BatteryChargingProtectionPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.swJeitaEnabled != BatteryHardwareReader.INVALID_INT
                || snapshot.stepChargingEnabled != BatteryHardwareReader.INVALID_INT
                || snapshot.fastchargeMode != BatteryHardwareReader.INVALID_INT
                || snapshot.chargeTermCurrentUa > 0;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        final List<String> parts = new ArrayList<>();
        if (snapshot.swJeitaEnabled != BatteryHardwareReader.INVALID_INT) {
            parts.add(mContext.getString(snapshot.swJeitaEnabled > 0
                    ? R.string.battery_info_protection_jeita_on
                    : R.string.battery_info_protection_jeita_off));
        }
        if (snapshot.stepChargingEnabled != BatteryHardwareReader.INVALID_INT) {
            parts.add(mContext.getString(snapshot.stepChargingEnabled > 0
                    ? R.string.battery_info_protection_step_on
                    : R.string.battery_info_protection_step_off));
        }
        if (snapshot.fastchargeMode != BatteryHardwareReader.INVALID_INT) {
            parts.add(mContext.getString(snapshot.fastchargeMode > 0
                    ? R.string.battery_info_protection_ffc_on
                    : R.string.battery_info_protection_ffc_off));
        }
        if (snapshot.chargeTermCurrentUa > 0) {
            final int termMa = (int) Math.round(snapshot.chargeTermCurrentUa / 1_000.0);
            parts.add(mContext.getString(R.string.battery_info_protection_term_current, termMa));
        }
        return parts.isEmpty() ? null : TextUtils.join(" • ", parts);
    }
}
