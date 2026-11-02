package com.example.mobilebanking.data.identity;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

/**
 * Mã định danh ổn định của thiết bị này (users/{uid}/devices/{deviceId}): SHA-256 của ANDROID_ID ghép với UUID sinh một lần
 * khi cài app, lấy 32 ký tự hex đầu. ANDROID_ID gắn với (khóa ký app, người dùng, thiết bị) nên thiết bị khác luôn ra mã khác;
 * UUID cài đặt làm mã đổi khi gỡ cài đặt (thiết bị tin cậy phải xác thực lại). Mã đã băm nên không lộ ANDROID_ID.
 */
public final class DeviceId {

    private static final String PREFS = "mav_device";
    private static final String KEY_INSTALL_UUID = "install_uuid";
    private static final String KEY_DEVICE_ID = "device_id_v2";

    private DeviceId() {
    }

    @NonNull
    public static synchronized String get(@NonNull Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = prefs.getString(KEY_DEVICE_ID, null);
        if (id != null) {
            return id;
        }
        String install = prefs.getString(KEY_INSTALL_UUID, null);
        if (install == null) {
            install = UUID.randomUUID().toString();
            prefs.edit().putString(KEY_INSTALL_UUID, install).apply();
        }
        String androidId = Settings.Secure.getString(context.getApplicationContext().getContentResolver(),
                Settings.Secure.ANDROID_ID);
        id = derive(androidId, install);
        prefs.edit().putString(KEY_DEVICE_ID, id).apply();
        return id;
    }

    /** Công thức tạo mã, tách riêng để test: ANDROID_ID có thể null trên máy lạ thì chỉ dùng UUID cài đặt. */
    @NonNull
    static String derive(@Nullable String androidId, @NonNull String installUuid) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(((androidId == null ? "" : androidId) + ":" + installUuid).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                hex.append(String.format("%02x", hash[i] & 0xFF));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 không khả dụng", e);
        }
    }
}
