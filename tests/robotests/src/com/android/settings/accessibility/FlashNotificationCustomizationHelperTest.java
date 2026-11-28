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

import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.DEFAULT_CALL_ALARM_SPEED_PERCENT;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.DEFAULT_OFF_DURATION_MS;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.DEFAULT_ON_DURATION_MS;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.DEFAULT_PULSE_COUNT;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.DEFAULT_TORCH_STRENGTH_PERCENT;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.SPEED_CUSTOM;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.SPEED_FAST;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.SPEED_NORMAL;
import static com.android.settings.accessibility.FlashNotificationCustomizationHelper.SPEED_VERY_FAST;

import static com.google.common.truth.Truth.assertThat;

import android.content.ContentResolver;
import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class FlashNotificationCustomizationHelperTest {

    private ContentResolver mContentResolver;

    @Before
    public void setUp() {
        final Context context = ApplicationProvider.getApplicationContext();
        mContentResolver = context.getContentResolver();
        FlashNotificationCustomizationHelper.resetToDefaults(mContentResolver);
        FlashNotificationCustomizationHelper.resetCacheForTesting();
    }

    @Test
    public void defaults_matchAospBaseline() {
        assertThat(FlashNotificationCustomizationHelper.getPulseCount(mContentResolver))
                .isEqualTo(DEFAULT_PULSE_COUNT);
        assertThat(FlashNotificationCustomizationHelper.getOnDurationMs(mContentResolver))
                .isEqualTo(DEFAULT_ON_DURATION_MS);
        assertThat(FlashNotificationCustomizationHelper.getOffDurationMs(mContentResolver))
                .isEqualTo(DEFAULT_OFF_DURATION_MS);
        assertThat(FlashNotificationCustomizationHelper.getSpeedPreset(mContentResolver))
                .isEqualTo(SPEED_NORMAL);
        assertThat(FlashNotificationCustomizationHelper.getTorchStrengthPercent(mContentResolver))
                .isEqualTo(DEFAULT_TORCH_STRENGTH_PERCENT);
        assertThat(FlashNotificationCustomizationHelper.getCallAlarmSpeedPercent(mContentResolver))
                .isEqualTo(DEFAULT_CALL_ALARM_SPEED_PERCENT);
    }

    @Test
    public void applySpeedPreset_updatesDurationsAndFrequency() {
        FlashNotificationCustomizationHelper.applySpeedPreset(mContentResolver, SPEED_VERY_FAST);

        assertThat(FlashNotificationCustomizationHelper.getOnDurationMs(mContentResolver))
                .isEqualTo(100);
        assertThat(FlashNotificationCustomizationHelper.getOffDurationMs(mContentResolver))
                .isEqualTo(100);
        assertThat(FlashNotificationCustomizationHelper.getSpeedPreset(mContentResolver))
                .isEqualTo(SPEED_VERY_FAST);
        assertThat(FlashNotificationCustomizationHelper.getFrequency(mContentResolver))
                .isWithin(0.01f).of(5.0f);

        FlashNotificationCustomizationHelper.applySpeedPreset(mContentResolver, SPEED_FAST);
        assertThat(FlashNotificationCustomizationHelper.getOnDurationMs(mContentResolver))
                .isEqualTo(200);
        assertThat(FlashNotificationCustomizationHelper.getOffDurationMs(mContentResolver))
                .isEqualTo(150);
    }

    @Test
    public void customDurations_switchesPresetToCustomAndPreservesExactValue() {
        FlashNotificationCustomizationHelper.setDurationsMs(mContentResolver, 333, 167);

        assertThat(FlashNotificationCustomizationHelper.getOnDurationMs(mContentResolver))
                .isEqualTo(333);
        assertThat(FlashNotificationCustomizationHelper.getOffDurationMs(mContentResolver))
                .isEqualTo(167);
        assertThat(FlashNotificationCustomizationHelper.getSpeedPreset(mContentResolver))
                .isEqualTo(SPEED_CUSTOM);
        assertThat(FlashNotificationCustomizationHelper.getFrequency(mContentResolver))
                .isWithin(0.01f).of(2.0f);

        // Slider snap must always remain on 10ms grid within [50, 2000].
        assertThat(FlashNotificationCustomizationHelper.snapToStep(333, 50, 2000, 10))
                .isEqualTo(330);
    }

    @Test
    public void applyFrequency_preservesValidBoundsAndGridAlignment() {
        FlashNotificationCustomizationHelper.applyFrequency(mContentResolver, 10.0f, true);
        assertThat(FlashNotificationCustomizationHelper.getOnDurationMs(mContentResolver))
                .isEqualTo(50);
        assertThat(FlashNotificationCustomizationHelper.getOffDurationMs(mContentResolver))
                .isEqualTo(50);

        FlashNotificationCustomizationHelper.applyFrequency(mContentResolver, 0.25f, true);
        assertThat(FlashNotificationCustomizationHelper.getOnDurationMs(mContentResolver))
                .isAtMost(2000);
        assertThat(FlashNotificationCustomizationHelper.getOffDurationMs(mContentResolver))
                .isAtMost(2000);
    }

    @Test
    public void callAlarmSpeed_andHardwareStrengthMapping() {
        assertThat(FlashNotificationCustomizationHelper.computeCallAlarmDurationMs(100))
                .isEqualTo(700);
        assertThat(FlashNotificationCustomizationHelper.computeCallAlarmDurationMs(200))
                .isEqualTo(350);
        assertThat(FlashNotificationCustomizationHelper.computeCallAlarmDurationMs(50))
                .isEqualTo(1400);

        assertThat(FlashNotificationCustomizationHelper.percentToHardwareLevel(100, 5))
                .isEqualTo(5);
        assertThat(FlashNotificationCustomizationHelper.percentToHardwareLevel(1, 5))
                .isEqualTo(1);
        assertThat(FlashNotificationCustomizationHelper.percentToHardwareLevel(50, 10))
                .isEqualTo(5);
        assertThat(FlashNotificationCustomizationHelper.percentToHardwareLevel(80, 1))
                .isEqualTo(1);
    }

    @Test
    public void resetToDefaults_restoresAllSixKeys() {
        FlashNotificationCustomizationHelper.setPulseCount(mContentResolver, 9);
        FlashNotificationCustomizationHelper.setDurationsMs(mContentResolver, 125, 175);
        FlashNotificationCustomizationHelper.setTorchStrengthPercent(mContentResolver, 45);
        FlashNotificationCustomizationHelper.setCallAlarmSpeedPercent(mContentResolver, 250);

        FlashNotificationCustomizationHelper.resetToDefaults(mContentResolver);

        assertThat(FlashNotificationCustomizationHelper.getPulseCount(mContentResolver))
                .isEqualTo(DEFAULT_PULSE_COUNT);
        assertThat(FlashNotificationCustomizationHelper.getOnDurationMs(mContentResolver))
                .isEqualTo(DEFAULT_ON_DURATION_MS);
        assertThat(FlashNotificationCustomizationHelper.getOffDurationMs(mContentResolver))
                .isEqualTo(DEFAULT_OFF_DURATION_MS);
        assertThat(FlashNotificationCustomizationHelper.getSpeedPreset(mContentResolver))
                .isEqualTo(SPEED_NORMAL);
        assertThat(FlashNotificationCustomizationHelper.getTorchStrengthPercent(mContentResolver))
                .isEqualTo(DEFAULT_TORCH_STRENGTH_PERCENT);
        assertThat(FlashNotificationCustomizationHelper.getCallAlarmSpeedPercent(mContentResolver))
                .isEqualTo(DEFAULT_CALL_ALARM_SPEED_PERCENT);
    }
}
