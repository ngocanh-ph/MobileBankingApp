package com.example.mobilebanking.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.AuthValidator;

/**
 * "Ghi nhớ đăng nhập": chỉ lưu số điện thoại và tên hiển thị để màn Đăng nhập chào đúng người lần sau.
 * Không lưu mật khẩu, không giữ phiên. CCCD và tên đăng nhập cán bộ không được lưu.
 */
public class LoginPreferences {

    private static final String PREFS = "mav_login_prefs";
    private static final String KEY_REMEMBER = "remember_enabled";
    private static final String KEY_PHONE = "remembered_phone";
    private static final String KEY_NAME = "remembered_name";
    private static final String KEY_UID = "remembered_uid";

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
        onLoginSucceeded(remember, loginId, null);
    }

    /** Như trên, kèm tên hiển thị để màn Đăng nhập chào lần sau. */
    public void onLoginSucceeded(boolean remember, @NonNull String loginId, @Nullable String displayName) {
        onLoginSucceeded(remember, loginId, displayName, null);
    }

    /** Như trên, kèm uid để màn Đăng nhập đọc đúng ảnh đại diện đã lưu của người này. */
    public void onLoginSucceeded(boolean remember, @NonNull String loginId, @Nullable String displayName,
                                 @Nullable String uid) {
        String id = AuthValidator.normalizeLoginId(loginId);
        SharedPreferences.Editor editor = prefs.edit().putBoolean(KEY_REMEMBER, remember);
        if (remember && AuthValidator.validatePhone(id) == null) {
            editor.putString(KEY_PHONE, id);
            if (uid == null || uid.isEmpty()) {
                editor.remove(KEY_UID);
            } else {
                editor.putString(KEY_UID, uid);
            }
            if (displayName == null || displayName.trim().isEmpty()) {
                editor.remove(KEY_NAME);
            } else {
                editor.putString(KEY_NAME, displayName.trim());
            }
        } else {
            editor.remove(KEY_PHONE).remove(KEY_NAME).remove(KEY_UID);
        }
        editor.apply();
    }

    /** uid của người đã nhớ, null nếu chưa có. */
    @Nullable
    public String getRememberedUid() {
        return getRememberedPhone() == null ? null : prefs.getString(KEY_UID, null);
    }

    /** Tên hiển thị đã nhớ cùng số điện thoại, null nếu chưa có. */
    @Nullable
    public String getRememberedName() {
        return getRememberedPhone() == null ? null : prefs.getString(KEY_NAME, null);
    }

    /**
     * Công tắc "Ghi nhớ số điện thoại" ở Cài đặt đăng nhập. Tắt thì xóa số đã lưu; bật thì lưu ngay số của người đang
     * đăng nhập (nếu có) để lần sau điền sẵn.
     */
    public void setRememberEnabled(boolean enabled, @Nullable String phone, @Nullable String displayName,
                                   @Nullable String uid) {
        if (enabled && phone != null) {
            onLoginSucceeded(true, phone, displayName, uid);
        } else if (enabled) {
            prefs.edit().putBoolean(KEY_REMEMBER, true).apply();
        } else {
            prefs.edit().putBoolean(KEY_REMEMBER, false).remove(KEY_PHONE).remove(KEY_NAME).remove(KEY_UID).apply();
        }
    }

    /** "Đổi tài khoản": quên người dùng đang nhớ, lần sau màn Đăng nhập hiện dạng nhập số điện thoại. */
    public void forgetAccount() {
        prefs.edit().remove(KEY_PHONE).remove(KEY_NAME).remove(KEY_UID).apply();
    }
}
