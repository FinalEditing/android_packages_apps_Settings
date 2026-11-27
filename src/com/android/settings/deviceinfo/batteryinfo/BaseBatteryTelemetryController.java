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
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

/**
 * Base preference controller for real-time battery telemetry items updated every second by
 * {@link BatteryInfoFragment}. Supports dynamic show/hide when a specific hardware sensor is
 * unavailable on the active kernel or when the charger is disconnected.
 */
public abstract class BaseBatteryTelemetryController extends BasePreferenceController {

    @Nullable
    private Preference mPreference;
    @Nullable
    private BatteryTelemetrySnapshot mSnapshot;

    protected BaseBatteryTelemetryController(@NonNull Context context, @NonNull String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
        if (mPreference != null && mSnapshot != null) {
            applySnapshot(mPreference, mSnapshot);
        }
    }

    @Override
    public void updateState(Preference preference) {
        mPreference = preference;
        if (mSnapshot != null) {
            applySnapshot(preference, mSnapshot);
        } else {
            super.updateState(preference);
        }
    }

    @Override
    public CharSequence getSummary() {
        final BatteryTelemetrySnapshot snapshot = getOrReadSnapshot();
        final CharSequence summary = formatSummary(snapshot);
        return summary != null ? summary : getUnavailableText();
    }

    /** Called on the main thread every second with a fresh atomic telemetry snapshot. */
    public final void onTelemetryUpdated(@NonNull BatteryTelemetrySnapshot snapshot) {
        mSnapshot = snapshot;
        if (mPreference != null) {
            applySnapshot(mPreference, snapshot);
        }
    }

    private void applySnapshot(@NonNull Preference preference,
            @NonNull BatteryTelemetrySnapshot snapshot) {
        final boolean visible = shouldShow(snapshot);
        preference.setVisible(visible);
        if (visible) {
            final CharSequence summary = formatSummary(snapshot);
            preference.setSummary(summary != null ? summary : getUnavailableText());
        }
    }

    @NonNull
    protected BatteryTelemetrySnapshot getOrReadSnapshot() {
        if (mSnapshot != null) {
            return mSnapshot;
        }
        return BatteryHardwareReader.getInstance(mContext).readSnapshot(mContext);
    }

    /**
     * Whether this preference should be visible for the given snapshot. Subclasses for optional
     * or charger-only sensors override this to hide themselves cleanly instead of displaying fake
     * values or cluttering the UI.
     */
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return true;
    }

    /** Formats the real hardware summary text, or returns {@code null} if unavailable. */
    @Nullable
    protected abstract CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot);

    @Nullable
    protected CharSequence getUnavailableText() {
        return null;
    }
}
