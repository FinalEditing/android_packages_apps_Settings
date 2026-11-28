/*
 * Copyright (C) 2023 The Android Open Source Project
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

import android.app.settings.SettingsEnums;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;
import com.android.settings.fuelgauge.BypassChargingPreferenceController;
import com.android.settings.overlay.FeatureFactory;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.core.AbstractPreferenceController;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.widget.FooterPreference;

import lineageos.providers.LineageSettings;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A fragment that displays live real-hardware battery and charging telemetry,
 * refreshing every second while visible.
 */
// LINT.IfChange
@SearchIndexable
public class BatteryInfoFragment extends DashboardFragment {

    public static final String TAG = "BatteryInfo";
    private static final String KEY_BATTERY_INFO_FOOTER = "battery_info_footer";
    private static final long REFRESH_INTERVAL_MS = 1000L;

    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean mReadInFlight = new AtomicBoolean(false);

    private ExecutorService mTelemetryExecutor;
    private FooterPreference mFooterPreference;
    private boolean mIsPolling;
    private boolean mReceiverRegistered;
    private boolean mObserverRegistered;

    private final ContentObserver mBypassObserver = new ContentObserver(mMainHandler) {
        @Override
        public void onChange(boolean selfChange, @Nullable Uri uri) {
            if (mIsPolling) {
                requestTelemetryRefresh();
            }
        }
    };

    private final Runnable mRefreshTicker = new Runnable() {
        @Override
        public void run() {
            if (!mIsPolling) {
                return;
            }
            requestTelemetryRefresh();
            mMainHandler.postDelayed(this, REFRESH_INTERVAL_MS);
        }
    };

    private final BroadcastReceiver mBatteryChangeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (mIsPolling) {
                requestTelemetryRefresh();
            }
        }
    };

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_BATTERY_INFORMATION;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.battery_info;
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        mFooterPreference = findPreference(KEY_BATTERY_INFO_FOOTER);
        mTelemetryExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "BatteryInfoTelemetry");
            t.setDaemon(true);
            return t;
        });
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        if (mFooterPreference != null) {
            mFooterPreference.setVisible(true);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        startLiveTelemetry();
    }

    @Override
    public void onStop() {
        stopLiveTelemetry();
        super.onStop();
    }

    @Override
    public void onDestroy() {
        stopLiveTelemetry();
        if (mTelemetryExecutor != null) {
            mTelemetryExecutor.shutdownNow();
            mTelemetryExecutor = null;
        }
        super.onDestroy();
    }

    private void startLiveTelemetry() {
        final Context context = getContext();
        if (context == null || mIsPolling) {
            return;
        }
        mIsPolling = true;
        if (!mReceiverRegistered) {
            final IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_BATTERY_CHANGED);
            filter.addAction(Intent.ACTION_POWER_CONNECTED);
            filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
            context.registerReceiver(mBatteryChangeReceiver, filter, Context.RECEIVER_EXPORTED);
            mReceiverRegistered = true;
        }
        if (!mObserverRegistered) {
            try {
                context.getContentResolver().registerContentObserver(
                        LineageSettings.System.getUriFor(
                                LineageSettings.System.CHARGING_CONTROL_BYPASS_ENABLED),
                        false,
                        mBypassObserver);
                context.getContentResolver().registerContentObserver(
                        Settings.Global.getUriFor(
                                BypassChargingPreferenceController.BYPASS_CHARGING_ACTIVE_SETTING),
                        false,
                        mBypassObserver);
                mObserverRegistered = true;
            } catch (Exception ignored) {
                // Ignore if ContentResolver unavailable
            }
        }
        mMainHandler.removeCallbacks(mRefreshTicker);
        mMainHandler.post(mRefreshTicker);
    }

    private void stopLiveTelemetry() {
        mIsPolling = false;
        mMainHandler.removeCallbacks(mRefreshTicker);
        final Context context = getContext();
        if (mReceiverRegistered && context != null) {
            try {
                context.unregisterReceiver(mBatteryChangeReceiver);
            } catch (IllegalArgumentException ignored) {
                // Already unregistered
            }
            mReceiverRegistered = false;
        }
        if (mObserverRegistered && context != null) {
            try {
                context.getContentResolver().unregisterContentObserver(mBypassObserver);
            } catch (Exception ignored) {
                // Already unregistered
            }
            mObserverRegistered = false;
        }
    }

    private void requestTelemetryRefresh() {
        final Context context = getContext();
        final ExecutorService executor = mTelemetryExecutor;
        if (context == null || executor == null || executor.isShutdown()) {
            return;
        }
        if (!mReadInFlight.compareAndSet(false, true)) {
            return;
        }
        final Context appContext = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        executor.execute(() -> {
            try {
                final BatteryTelemetrySnapshot snapshot =
                        BatteryHardwareReader.getInstance(appContext).readSnapshot(appContext);
                mMainHandler.post(() -> dispatchSnapshot(snapshot));
            } finally {
                mReadInFlight.set(false);
            }
        });
    }

    private void dispatchSnapshot(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (!isAdded() || !mIsPolling) {
            return;
        }
        for (List<AbstractPreferenceController> controllerList : getPreferenceControllers()) {
            for (AbstractPreferenceController controller : controllerList) {
                if (controller instanceof BaseBatteryTelemetryController) {
                    ((BaseBatteryTelemetryController) controller).onTelemetryUpdated(snapshot);
                }
            }
        }
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.battery_info) {
                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return FeatureFactory.getFeatureFactory()
                            .getBatterySettingsFeatureProvider()
                            .isBatteryInfoEnabled(context);
                }
            };
}
// LINT.ThenChange(BatteryInfoApiScreen.kt)
