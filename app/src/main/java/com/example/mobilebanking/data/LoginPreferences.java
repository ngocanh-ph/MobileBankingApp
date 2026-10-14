package com.example.mobilebanking.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.AuthValidator;

/**
 * "Ghi nhớ đăng nhập": chỉ lưu số điện thoại để điền sẵn vào ô tài khoản lần sau.
 * Không lưu mật khẩu, không giữ phiên. CCCD và tên đăng nhập cán bộ không được lưu.
 */
public class LoginPreferences {

    private static final String PREFS = "mav_login_prefs";
    private static final String KEY_REMEMBER = "remember_enabled";
    private static final String KEY_PHONE = "remembered_phone";

    private final SharedPreferences prefs;

    public LoginPreferences(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Trạng thái ô tick; mặc định bật như thiết kế. */
    public boolean isRememberEnabled() {
        return prefs.getBoolean(KEY_REMEMBER, true);
    }

    /** Số điện thoại đã nhớ, null nếu chưa có hoặc đang tắt. */
    @Nullable
    public String getRememberedPhone() {
        return isRememberEnabled() ? prefs.getString(KEY_PHONE, null) : null;
    }

    /**
     * Gọi sau khi đăng nhập thành công. Bật thì lưu số điện thoại (bỏ qua nếu mã nhập vào
     * không phải số điện thoại); tắt thì xóa số đã lưu.
     */
    public void onLoginSucceeded(boolean remember, @NonNull String loginId) {
        String id = AuthValidator.normalizeLoginId(loginId);
        SharedPreferences.Editor editor = prefs.edit().putBoolean(KEY_REMEMBER, remember);
        if (remember && AuthValidator.validatePhone(id) == null) {
            editor.putString(KEY_PHONE, id);
        } else {
            editor.remove(KEY_PHONE);
        }
        editor.apply();
    }
}
