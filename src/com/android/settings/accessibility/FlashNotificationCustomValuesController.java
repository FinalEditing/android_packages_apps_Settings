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
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

import java.util.Locale;

/**
 * Preference controller that opens an exact custom numeric input dialog allowing the user to
 * enter arbitrary custom values for every Flash Notification parameter.
 */
public class FlashNotificationCustomValuesController extends BasePreferenceController {

    @Nullable
    private Fragment mHostFragment;

    public FlashNotificationCustomValuesController(
            @NonNull Context context, @NonNull String preferenceKey) {
        super(context, preferenceKey);
    }

    public void setHostFragment(@Nullable Fragment hostFragment) {
        mHostFragment = hostFragment;
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean handlePreferenceTreeClick(@NonNull Preference preference) {
        if (!getPreferenceKey().equals(preference.getKey())) {
            return super.handlePreferenceTreeClick(preference);
        }
        final Context dialogContext = mHostFragment != null && mHostFragment.getContext() != null
                ? mHostFragment.getContext()
                : mContext;
        showCustomValuesDialog(dialogContext);
        return true;
    }

    /** Displays the exact custom values dialog with live Frequency <-> On/Off synchronization. */
    public static void showCustomValuesDialog(@NonNull Context context) {
        final ContentResolver cr = context.getContentResolver();
        final View view = LayoutInflater.from(context)
                .inflate(R.layout.dialog_flash_notification_custom_values, null);

        final EditText pulseEdit = view.findViewById(R.id.edit_flash_pulse_count);
        final EditText freqEdit = view.findViewById(R.id.edit_flash_frequency);
        final EditText onEdit = view.findViewById(R.id.edit_flash_on_ms);
        final EditText offEdit = view.findViewById(R.id.edit_flash_off_ms);
        final EditText strengthEdit = view.findViewById(R.id.edit_flash_torch_strength);
        final EditText callAlarmEdit = view.findViewById(R.id.edit_flash_call_alarm_speed);

        final int initPulse = FlashNotificationCustomizationHelper.getPulseCount(cr);
        final int initOn = FlashNotificationCustomizationHelper.getOnDurationMs(cr);
        final int initOff = FlashNotificationCustomizationHelper.getOffDurationMs(cr);
        final float initFreq = FlashNotificationCustomizationHelper.computeFrequency(
                initOn, initOff);
        final int initStrength = FlashNotificationCustomizationHelper.getTorchStrengthPercent(cr);
        final int initCallAlarm = FlashNotificationCustomizationHelper.getCallAlarmSpeedPercent(cr);

        pulseEdit.setText(String.valueOf(initPulse));
        freqEdit.setText(String.format(Locale.US, "%.2f", initFreq));
        onEdit.setText(String.valueOf(initOn));
        offEdit.setText(String.valueOf(initOff));
        strengthEdit.setText(String.valueOf(initStrength));
        callAlarmEdit.setText(String.valueOf(initCallAlarm));

        final boolean[] syncing = {false};

        freqEdit.addTextChangedListener(new SimpleAfterTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (syncing[0] || !freqEdit.hasFocus()) {
                    return;
                }
                final Float parsedFreq = parseFloatOrNull(s.toString());
                if (parsedFreq == null || parsedFreq <= 0f) {
                    return;
                }
                final int curOn = parseIntOrDefault(onEdit.getText().toString(), initOn);
                final int curOff = parseIntOrDefault(offEdit.getText().toString(), initOff);
                final int[] pair = FlashNotificationCustomizationHelper
                        .computeDurationsForFrequency(
                                parsedFreq, curOn, curOff, /* snapToSliderStep= */ false);
                syncing[0] = true;
                try {
                    onEdit.setText(String.valueOf(pair[0]));
                    offEdit.setText(String.valueOf(pair[1]));
                } finally {
                    syncing[0] = false;
                }
            }
        });

        final TextWatcher durationWatcher = new SimpleAfterTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (syncing[0] || (!onEdit.hasFocus() && !offEdit.hasFocus())) {
                    return;
                }
                final Integer parsedOn = parseIntOrNull(onEdit.getText().toString());
                final Integer parsedOff = parseIntOrNull(offEdit.getText().toString());
                if (parsedOn == null || parsedOff == null || parsedOn <= 0 || parsedOff <= 0) {
                    return;
                }
                final float computedFreq = FlashNotificationCustomizationHelper.computeFrequency(
                        FlashNotificationCustomizationHelper.clamp(
                                parsedOn,
                                FlashNotificationCustomizationHelper.MIN_DURATION_MS,
                                FlashNotificationCustomizationHelper.MAX_DURATION_MS),
                        FlashNotificationCustomizationHelper.clamp(
                                parsedOff,
                                FlashNotificationCustomizationHelper.MIN_DURATION_MS,
                                FlashNotificationCustomizationHelper.MAX_DURATION_MS));
                syncing[0] = true;
                try {
                    freqEdit.setText(String.format(Locale.US, "%.2f", computedFreq));
                } finally {
                    syncing[0] = false;
                }
            }
        };
        onEdit.addTextChangedListener(durationWatcher);
        offEdit.addTextChangedListener(durationWatcher);

        new AlertDialog.Builder(context)
                .setTitle(R.string.flash_notification_custom_values_dialog_title)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.flash_notification_custom_values_apply, (d, w) -> {
                    final int pulse = parseIntOrDefault(pulseEdit.getText().toString(), initPulse);
                    final int onMs = parseIntOrDefault(onEdit.getText().toString(), initOn);
                    final int offMs = parseIntOrDefault(offEdit.getText().toString(), initOff);
                    final int strength = parseIntOrDefault(
                            strengthEdit.getText().toString(), initStrength);
                    final int callAlarm = parseIntOrDefault(
                            callAlarmEdit.getText().toString(), initCallAlarm);

                    FlashNotificationCustomizationHelper.setPulseCount(cr, pulse);
                    FlashNotificationCustomizationHelper.setDurationsMs(cr, onMs, offMs);
                    FlashNotificationCustomizationHelper.setTorchStrengthPercent(cr, strength);
                    FlashNotificationCustomizationHelper.setCallAlarmSpeedPercent(cr, callAlarm);

                    Toast.makeText(context, R.string.flash_notification_custom_values_applied,
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Nullable
    private static Integer parseIntOrNull(@Nullable String raw) {
        if (raw == null) return null;
        final String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static int parseIntOrDefault(@Nullable String raw, int fallback) {
        final Integer parsed = parseIntOrNull(raw);
        return parsed != null ? parsed : fallback;
    }

    @Nullable
    private static Float parseFloatOrNull(@Nullable String raw) {
        if (raw == null) return null;
        final String trimmed = raw.trim().replace(',', '.');
        if (trimmed.isEmpty()) return null;
        try {
            return Float.parseFloat(trimmed);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private abstract static class SimpleAfterTextWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }
    }
}
