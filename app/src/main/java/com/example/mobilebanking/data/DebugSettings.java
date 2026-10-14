package com.example.mobilebanking.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Cài đặt chỉ dùng khi phát triển (bản debug). Hiện có "Giả lập thiết bị mới": khi bật, luồng chuyển tiền coi
 * thiết bị là mới nên BiometricRule nhận newDevice = true. Màn Cá nhân chỉ hiện công tắc khi BuildConfig.DEBUG.
 */
public class DebugSettings {

    private static final String PREFS = "mav_debug_settings";
    private static final String KEY_SIMULATE_NEW_DEVICE = "simulate_new_device";

    private final SharedPreferences prefs;

    public DebugSettings(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isSimulateNewDevice() {
        return prefs.getBoolean(KEY_SIMULATE_NEW_DEVICE, false);
    }

    public void setSimulateNewDevice(boolean enabled) {
        prefs.edit().putBoolean(KEY_SIMULATE_NEW_DEVICE, enabled).apply();
    }
}
