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
import android.content.Intent;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.FeatureFlagUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.settings.R;

import java.util.Locale;

/**
 * Shared math, preset, persistence, and capability helper for Flash Notification Customization.
 */
public final class FlashNotificationCustomizationHelper {

    private static final String TAG = "FlashNotifCustomHelper";

    public static final int DEFAULT_PULSE_COUNT = 2;
    public static final int MIN_PULSE_COUNT = 1;
    public static final int MAX_PULSE_COUNT = 20;

    public static final int DEFAULT_ON_DURATION_MS = 350;
    public static final int DEFAULT_OFF_DURATION_MS = 250;
    public static final int MIN_DURATION_MS = 50;
    public static final int MAX_DURATION_MS = 2000;
    public static final int DURATION_SLIDER_STEP_MS = 10;

    public static final int FREQUENCY_MIN_POS = 1;    // 0.25 pulses/sec
    public static final int FREQUENCY_MAX_POS = 40;   // 10.00 pulses/sec
    public static final float FREQUENCY_STEP = 0.25f;
    public static final float MIN_FREQUENCY = 0.25f;
    public static final float MAX_FREQUENCY = 10.0f;

    public static final int DEFAULT_TORCH_STRENGTH_PERCENT = 100;
    public static final int MIN_TORCH_STRENGTH_PERCENT = 1;
    public static final int MAX_TORCH_STRENGTH_PERCENT = 100;

    public static final int DEFAULT_CALL_ALARM_SPEED_PERCENT = 100;
    public static final int MIN_CALL_ALARM_SPEED_PERCENT = 25;
    public static final int MAX_CALL_ALARM_SPEED_PERCENT = 500;
    public static final int CALL_ALARM_SPEED_SLIDER_STEP = 5;
    public static final int BASE_SEQUENCE_DURATION_MS = 700;

    public static final int SPEED_VERY_SLOW = 0;
    public static final int SPEED_SLOW = 1;
    public static final int SPEED_NORMAL = 2;
    public static final int SPEED_FAST = 3;
    public static final int SPEED_VERY_FAST = 4;
    public static final int SPEED_CUSTOM = 5;

    private static final int[][] PRESET_DURATIONS_MS = {
            {700, 700}, // SPEED_VERY_SLOW (~0.71 /s)
            {500, 400}, // SPEED_SLOW      (~1.11 /s)
            {350, 250}, // SPEED_NORMAL    (~1.67 /s, AOSP default)
            {200, 150}, // SPEED_FAST      (~2.86 /s)
            {100, 100}, // SPEED_VERY_FAST (5.00 /s)
    };

    @Nullable
    private static Integer sCachedMaxTorchStrengthLevel = null;

    private FlashNotificationCustomizationHelper() {
    }

    /** Returns true when Flash Notifications is supported and at least one mode is enabled. */
    public static boolean isCustomizationAvailable(@NonNull Context context) {
        final boolean isFeatureOn = FeatureFlagUtils.isEnabled(
                context, FeatureFlagUtils.SETTINGS_FLASH_NOTIFICATIONS);
        if (!isFeatureOn) {
            return false;
        }
        return FlashNotificationsUtil.getFlashNotificationsState(context)
                != FlashNotificationsUtil.State.OFF;
    }

    public static int getPulseCount(@NonNull ContentResolver cr) {
        return clamp(Settings.System.getInt(cr,
                Settings.System.FLASH_NOTIFICATION_PULSE_COUNT, DEFAULT_PULSE_COUNT),
                MIN_PULSE_COUNT, MAX_PULSE_COUNT);
    }

    public static boolean setPulseCount(@NonNull ContentResolver cr, int count) {
        return Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_PULSE_COUNT,
                clamp(count, MIN_PULSE_COUNT, MAX_PULSE_COUNT));
    }

    public static int getOnDurationMs(@NonNull ContentResolver cr) {
        return clamp(Settings.System.getInt(cr,
                Settings.System.FLASH_NOTIFICATION_ON_DURATION_MS, DEFAULT_ON_DURATION_MS),
                MIN_DURATION_MS, MAX_DURATION_MS);
    }

    public static int getOffDurationMs(@NonNull ContentResolver cr) {
        return clamp(Settings.System.getInt(cr,
                Settings.System.FLASH_NOTIFICATION_OFF_DURATION_MS, DEFAULT_OFF_DURATION_MS),
                MIN_DURATION_MS, MAX_DURATION_MS);
    }

    public static boolean setOnDurationMs(@NonNull ContentResolver cr, int onMs) {
        final int clampedOn = clamp(onMs, MIN_DURATION_MS, MAX_DURATION_MS);
        final int currentOff = getOffDurationMs(cr);
        final boolean ok = Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_ON_DURATION_MS, clampedOn);
        Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_SPEED_PRESET,
                detectMatchingPreset(clampedOn, currentOff));
        return ok;
    }

    public static boolean setOffDurationMs(@NonNull ContentResolver cr, int offMs) {
        final int clampedOff = clamp(offMs, MIN_DURATION_MS, MAX_DURATION_MS);
        final int currentOn = getOnDurationMs(cr);
        final boolean ok = Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_OFF_DURATION_MS, clampedOff);
        Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_SPEED_PRESET,
                detectMatchingPreset(currentOn, clampedOff));
        return ok;
    }

    public static void setDurationsMs(@NonNull ContentResolver cr, int onMs, int offMs) {
        final int clampedOn = clamp(onMs, MIN_DURATION_MS, MAX_DURATION_MS);
        final int clampedOff = clamp(offMs, MIN_DURATION_MS, MAX_DURATION_MS);
        Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_ON_DURATION_MS, clampedOn);
        Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_OFF_DURATION_MS, clampedOff);
        Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_SPEED_PRESET,
                detectMatchingPreset(clampedOn, clampedOff));
    }

    public static int getSpeedPreset(@NonNull ContentResolver cr) {
        final int onMs = getOnDurationMs(cr);
        final int offMs = getOffDurationMs(cr);
        final int stored = clamp(Settings.System.getInt(cr,
                Settings.System.FLASH_NOTIFICATION_SPEED_PRESET, SPEED_NORMAL),
                SPEED_VERY_SLOW, SPEED_CUSTOM);
        if (stored == SPEED_CUSTOM) {
            return SPEED_CUSTOM;
        }
        return detectMatchingPreset(onMs, offMs);
    }

    public static boolean applySpeedPreset(@NonNull ContentResolver cr, int preset) {
        final int clamped = clamp(preset, SPEED_VERY_SLOW, SPEED_CUSTOM);
        if (clamped == SPEED_CUSTOM) {
            return Settings.System.putInt(
                    cr, Settings.System.FLASH_NOTIFICATION_SPEED_PRESET, SPEED_CUSTOM);
        }
        final int[] pair = PRESET_DURATIONS_MS[clamped];
        Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_ON_DURATION_MS, pair[0]);
        Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_OFF_DURATION_MS, pair[1]);
        return Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_SPEED_PRESET, clamped);
    }

    public static int detectMatchingPreset(int onMs, int offMs) {
        for (int i = 0; i < PRESET_DURATIONS_MS.length; i++) {
            if (PRESET_DURATIONS_MS[i][0] == onMs && PRESET_DURATIONS_MS[i][1] == offMs) {
                return i;
            }
        }
        return SPEED_CUSTOM;
    }

    /** Computes actual notification flash frequency in pulses per second from on/off durations. */
    public static float computeFrequency(int onMs, int offMs) {
        final int totalCycleMs = Math.max(MIN_DURATION_MS * 2, onMs + offMs);
        return 1000f / totalCycleMs;
    }

    public static float getFrequency(@NonNull ContentResolver cr) {
        return computeFrequency(getOnDurationMs(cr), getOffDurationMs(cr));
    }

    public static int frequencyToSliderPos(float frequency) {
        final float clamped = Math.max(MIN_FREQUENCY, Math.min(MAX_FREQUENCY, frequency));
        return clamp(Math.round(clamped / FREQUENCY_STEP), FREQUENCY_MIN_POS, FREQUENCY_MAX_POS);
    }

    public static float sliderPosToFrequency(int pos) {
        return clamp(pos, FREQUENCY_MIN_POS, FREQUENCY_MAX_POS) * FREQUENCY_STEP;
    }

    /**
     * Converts a desired frequency (pulses/sec) into (onMs, offMs) while preserving the current
     * duty-cycle ratio within [0.25, 0.75] and clamping each duration to [50, 2000] ms.
     */
    public static int[] computeDurationsForFrequency(float frequency, int currentOnMs,
            int currentOffMs, boolean snapToSliderStep) {
        final float clampedFreq = Math.max(MIN_FREQUENCY, Math.min(MAX_FREQUENCY, frequency));
        final int targetCycleMs = clamp(
                Math.round(1000f / clampedFreq), MIN_DURATION_MS * 2, MAX_DURATION_MS * 2);
        final float rawRatio = (currentOnMs + currentOffMs) > 0
                ? (float) currentOnMs / (float) (currentOnMs + currentOffMs)
                : (float) DEFAULT_ON_DURATION_MS
                        / (float) (DEFAULT_ON_DURATION_MS + DEFAULT_OFF_DURATION_MS);
        final float dutyRatio = Math.max(0.25f, Math.min(0.75f, rawRatio));

        int onMs = Math.round(targetCycleMs * dutyRatio);
        int offMs = targetCycleMs - onMs;

        if (snapToSliderStep) {
            onMs = snapToStep(onMs, MIN_DURATION_MS, MAX_DURATION_MS, DURATION_SLIDER_STEP_MS);
            offMs = snapToStep(
                    targetCycleMs - onMs, MIN_DURATION_MS, MAX_DURATION_MS,
                    DURATION_SLIDER_STEP_MS);
        } else {
            onMs = clamp(onMs, MIN_DURATION_MS, MAX_DURATION_MS);
            offMs = clamp(targetCycleMs - onMs, MIN_DURATION_MS, MAX_DURATION_MS);
        }
        return new int[] {onMs, offMs};
    }

    public static void applyFrequency(@NonNull ContentResolver cr, float frequency,
            boolean snapToSliderStep) {
        final int[] pair = computeDurationsForFrequency(
                frequency, getOnDurationMs(cr), getOffDurationMs(cr), snapToSliderStep);
        setDurationsMs(cr, pair[0], pair[1]);
    }

    public static int getTorchStrengthPercent(@NonNull ContentResolver cr) {
        return clamp(Settings.System.getInt(cr,
                Settings.System.FLASH_NOTIFICATION_TORCH_STRENGTH, DEFAULT_TORCH_STRENGTH_PERCENT),
                MIN_TORCH_STRENGTH_PERCENT, MAX_TORCH_STRENGTH_PERCENT);
    }

    public static boolean setTorchStrengthPercent(@NonNull ContentResolver cr, int percent) {
        return Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_TORCH_STRENGTH,
                clamp(percent, MIN_TORCH_STRENGTH_PERCENT, MAX_TORCH_STRENGTH_PERCENT));
    }

    public static int getCallAlarmSpeedPercent(@NonNull ContentResolver cr) {
        return clamp(Settings.System.getInt(cr,
                Settings.System.FLASH_NOTIFICATION_CALL_ALARM_SPEED,
                DEFAULT_CALL_ALARM_SPEED_PERCENT),
                MIN_CALL_ALARM_SPEED_PERCENT, MAX_CALL_ALARM_SPEED_PERCENT);
    }

    public static boolean setCallAlarmSpeedPercent(@NonNull ContentResolver cr, int speedPercent) {
        return Settings.System.putInt(cr, Settings.System.FLASH_NOTIFICATION_CALL_ALARM_SPEED,
                clamp(speedPercent, MIN_CALL_ALARM_SPEED_PERCENT, MAX_CALL_ALARM_SPEED_PERCENT));
    }

    /** Returns the computed on/off pulse duration (ms) for call and alarm sequences. */
    public static int computeCallAlarmDurationMs(int speedPercent) {
        final int clamped = clamp(
                speedPercent, MIN_CALL_ALARM_SPEED_PERCENT, MAX_CALL_ALARM_SPEED_PERCENT);
        return clamp(Math.round(BASE_SEQUENCE_DURATION_MS * 100f / clamped),
                MIN_DURATION_MS, MAX_DURATION_MS);
    }

    /** Restores all 6 Flash Notification Customization settings to AOSP defaults. */
    public static void resetToDefaults(@NonNull ContentResolver cr) {
        Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_PULSE_COUNT, DEFAULT_PULSE_COUNT);
        Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_ON_DURATION_MS, DEFAULT_ON_DURATION_MS);
        Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_OFF_DURATION_MS, DEFAULT_OFF_DURATION_MS);
        Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_SPEED_PRESET, SPEED_NORMAL);
        Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_TORCH_STRENGTH,
                DEFAULT_TORCH_STRENGTH_PERCENT);
        Settings.System.putInt(
                cr, Settings.System.FLASH_NOTIFICATION_CALL_ALARM_SPEED,
                DEFAULT_CALL_ALARM_SPEED_PERCENT);
    }

    /**
     * Queries the maximum torch strength level supported by the rear flash camera, or returns
     * {@code 1} when the device only supports binary torch mode or has no rear flash.
     */
    public static int getMaxTorchStrengthLevel(@NonNull Context context) {
        if (sCachedMaxTorchStrengthLevel != null) {
            return sCachedMaxTorchStrengthLevel;
        }
        int maxLevel = 1;
        final CameraManager cameraManager = context.getSystemService(CameraManager.class);
        if (cameraManager != null) {
            try {
                for (String id : cameraManager.getCameraIdList()) {
                    final CameraCharacteristics c = cameraManager.getCameraCharacteristics(id);
                    final Boolean flashAvailable = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    final Integer lensFacing = c.get(CameraCharacteristics.LENS_FACING);
                    if (Boolean.TRUE.equals(flashAvailable)
                            && lensFacing != null
                            && lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                        final Integer max = c.get(
                                CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
                        if (max != null && max > 1) {
                            maxLevel = max;
                        }
                        break;
                    }
                }
            } catch (CameraAccessException | RuntimeException e) {
                Log.w(TAG, "Unable to query torch max strength level", e);
            }
        }
        sCachedMaxTorchStrengthLevel = maxLevel;
        return maxLevel;
    }

    /** Maps a 1..100% strength value to a 1..maxLevel hardware step. */
    public static int percentToHardwareLevel(int percent, int maxLevel) {
        if (maxLevel <= 1) {
            return 1;
        }
        final int clampedPct = clamp(
                percent, MIN_TORCH_STRENGTH_PERCENT, MAX_TORCH_STRENGTH_PERCENT);
        return clamp(Math.round((clampedPct / 100f) * maxLevel), 1, maxLevel);
    }

    public static void triggerPreview(@NonNull Context context, int previewType) {
        final Intent intent = new Intent(FlashNotificationsUtil.ACTION_FLASH_NOTIFICATION_START_PREVIEW);
        intent.putExtra(FlashNotificationsUtil.EXTRA_FLASH_NOTIFICATION_PREVIEW_TYPE, previewType);
        context.sendBroadcastAsUser(intent, UserHandle.SYSTEM);
    }

    /** Snaps a value onto the valid grid {@code min + k * step} within {@code [min, max]}. */
    public static int snapToStep(int value, int min, int max, int step) {
        final int clamped = clamp(value, min, max);
        if (step <= 1) {
            return clamped;
        }
        final int steps = Math.round((clamped - min) / (float) step);
        return clamp(min + steps * step, min, max);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    @NonNull
    public static String getSpeedLabel(@NonNull Context context, int speedPreset) {
        final int resId = switch (speedPreset) {
            case SPEED_VERY_SLOW -> R.string.flash_notification_speed_very_slow;
            case SPEED_SLOW -> R.string.flash_notification_speed_slow;
            case SPEED_NORMAL -> R.string.flash_notification_speed_normal;
            case SPEED_FAST -> R.string.flash_notification_speed_fast;
            case SPEED_VERY_FAST -> R.string.flash_notification_speed_very_fast;
            default -> R.string.flash_notification_speed_custom;
        };
        return context.getString(resId);
    }

    @NonNull
    public static String getCallAlarmSpeedLabel(@NonNull Context context, int speedPercent) {
        if (speedPercent <= 55) {
            return context.getString(R.string.flash_notification_speed_very_slow);
        } else if (speedPercent < 90) {
            return context.getString(R.string.flash_notification_speed_slow);
        } else if (speedPercent <= 115) {
            return context.getString(R.string.flash_notification_speed_normal);
        } else if (speedPercent <= 185) {
            return context.getString(R.string.flash_notification_speed_fast);
        } else if (speedPercent <= 325) {
            return context.getString(R.string.flash_notification_speed_very_fast);
        } else {
            return context.getString(R.string.flash_notification_call_alarm_speed_rapid);
        }
    }

    @NonNull
    public static String buildEntrySummary(@NonNull Context context) {
        final ContentResolver cr = context.getContentResolver();
        final int pulses = getPulseCount(cr);
        final String pulseText = pulses == 1
                ? context.getString(R.string.flash_notification_pulse_count_short_single)
                : context.getString(R.string.flash_notification_pulse_count_short_multiple, pulses);
        final int speed = getSpeedPreset(cr);
        final float freq = getFrequency(cr);
        final String speedPart = String.format(
                Locale.getDefault(), "%s (%.1f/s)", getSpeedLabel(context, speed), freq);
        final int strength = getTorchStrengthPercent(cr);
        return context.getString(
                R.string.flash_notification_customization_summary_format,
                pulseText, speedPart, strength);
    }

    @VisibleForTesting
    static void resetCacheForTesting() {
        sCachedMaxTorchStrengthLevel = null;
    }
}
