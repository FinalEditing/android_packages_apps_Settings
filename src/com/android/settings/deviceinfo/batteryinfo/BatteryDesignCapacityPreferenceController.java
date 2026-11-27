/*
 * Copyright (C) 2023 The Android Open Source Project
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
import android.os.SystemProperties;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

/**
 * Displays real hardware battery design capacity from fuel gauge / power_supply (or
 * ro.rising.battery_capacity if explicitly supplied by the maintainer) without fabricating
 * values from static PowerProfile XML.
 */
public class BatteryDesignCapacityPreferenceController extends BaseBatteryTelemetryController {

    public BatteryDesignCapacityPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        int overrideMah = getMaintainerDesignCapacityMah();
        if (overrideMah > 0) {
            return mContext.getString(R.string.battery_design_capacity_summary, overrideMah);
        }
        if (snapshot.designCapacityUah > 0) {
            int designMah = (int) Math.round(snapshot.designCapacityUah / 1_000.0);
            return mContext.getString(R.string.battery_design_capacity_summary, designMah);
        }
        return null;
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getString(R.string.battery_design_capacity_not_available);
    }

    static int getMaintainerDesignCapacityMah() {
        int capacityMah = SystemProperties.getInt("ro.rising.battery_capacity", 0);
        return (capacityMah > 0 && capacityMah <= 1_000_000) ? capacityMah : 0;
    }
}
