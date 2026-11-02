package com.example.mobilebanking.data.identity;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Cài đặt chỉ dùng khi phát triển (bản debug). "Giả lập thiết bị mới": luồng chuyển tiền coi thiết bị là mới nên
 * BiometricRule nhận newDevice = true. "Giả lập lỗi giao dịch": giao dịch kế tiếp thất bại (lỗi hệ thống).
 * Màn Cá nhân chỉ hiện các công tắc này khi BuildConfig.DEBUG.
 */
public class DebugSettings {

    private static final String PREFS = "mav_debug_settings";
    private static final String KEY_SIMULATE_NEW_DEVICE = "simulate_new_device";
    private static final String KEY_SIMULATE_TRANSFER_ERROR = "simulate_transfer_error";
    private static final String KEY_ALLOW_FIXED_OTP = "allow_fixed_otp";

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

    /** Khi bật, giao dịch chuyển tiền kế tiếp thất bại với lỗi hệ thống để demo màn Thất bại. */
    public boolean isSimulateTransferError() {
        return prefs.getBoolean(KEY_SIMULATE_TRANSFER_ERROR, false);
    }

    public void setSimulateTransferError(boolean enabled) {
        prefs.edit().putBoolean(KEY_SIMULATE_TRANSFER_ERROR, enabled).apply();
    }

    /**
     * Cho phép mã Smart OTP cố định 123456 (và bỏ qua vân tay khi xác thực thiết bị mới) để thử trên máy ảo chưa đăng ký
     * sinh trắc học. Chỉ có tác dụng khi BuildConfig.DEBUG; mặc định TẮT.
     */
    public boolean isAllowFixedOtp() {
        return com.example.mobilebanking.BuildConfig.DEBUG && prefs.getBoolean(KEY_ALLOW_FIXED_OTP, false);
    }

    public void setAllowFixedOtp(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALLOW_FIXED_OTP, enabled).apply();
    }
}
