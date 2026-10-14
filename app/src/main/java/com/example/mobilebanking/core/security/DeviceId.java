package com.example.mobilebanking.core.security;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import java.util.UUID;

/** Mã định danh cài đặt ứng dụng, dùng để nhận biết "thiết bị mới". Sinh một lần và lưu cục bộ. */
public final class DeviceId {

    private static final String PREFS = "mav_device";
    private static final String KEY_DEVICE_ID = "device_id";

    private DeviceId() {
    }

    @NonNull
    public static synchronized String get(@NonNull Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = prefs.getString(KEY_DEVICE_ID, null);
        if (id == null) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString(KEY_DEVICE_ID, id).apply();
        }
        return id;
    }
}
