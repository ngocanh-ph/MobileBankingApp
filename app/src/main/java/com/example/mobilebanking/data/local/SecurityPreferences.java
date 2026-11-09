package com.example.mobilebanking.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Cài đặt bảo mật của thiết bị này (SharedPreferences): bật đăng nhập bằng sinh trắc học và dùng sinh trắc học để mở khóa
 * Smart OTP. Chỉ lưu cờ bật/tắt, không lưu bất kỳ dữ liệu sinh trắc hay mật khẩu nào (Android giữ vân tay/khuôn mặt).
 */
public class SecurityPreferences {

    private static final String PREFS = "mav_security_prefs";
    private static final String KEY_BIOMETRIC_LOGIN = "biometric_login_";
    private static final String KEY_OTP_BIOMETRIC = "otp_biometric_";
    private static final String KEY_FACE_ID = "face_id_";

    private final SharedPreferences prefs;

    public SecurityPreferences(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isBiometricLoginEnabled(@NonNull String userId) {
        return prefs.getBoolean(KEY_BIOMETRIC_LOGIN + userId, false);
    }

    public void setBiometricLoginEnabled(@NonNull String userId, boolean enabled) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOGIN + userId, enabled).apply();
    }

    public boolean isOtpBiometricEnabled(@NonNull String userId) {
        return prefs.getBoolean(KEY_OTP_BIOMETRIC + userId, false);
    }

    public void setOtpBiometricEnabled(@NonNull String userId, boolean enabled) {
        prefs.edit().putBoolean(KEY_OTP_BIOMETRIC + userId, enabled).apply();
    }

    /**
     * FaceID: khách bật để xác nhận giao dịch nhỏ bằng khuôn mặt thay cho nhập Smart OTP. Chỉ là lựa chọn của khách; giao
     * dịch lớn luôn bắt buộc quét mặt rồi Smart OTP theo BiometricRule dù công tắc bật hay tắt.
     */
    public boolean isFaceIdEnabled(@NonNull String userId) {
        return prefs.getBoolean(KEY_FACE_ID + userId, false);
    }

    public void setFaceIdEnabled(@NonNull String userId, boolean enabled) {
        prefs.edit().putBoolean(KEY_FACE_ID + userId, enabled).apply();
    }
}
