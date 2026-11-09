package com.example.mobilebanking.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.LoginAttemptPolicy;

/** Lưu bộ đếm lần đăng nhập sai theo số điện thoại trong SharedPreferences của ứng dụng (không chứa mật khẩu). */
public final class PrefsLoginAttemptStore implements LoginAttemptPolicy.Store {

    private static final String FILE = "mav_login_attempts";
    private final SharedPreferences prefs;

    public PrefsLoginAttemptStore(@NonNull Context context) {
        this.prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    @NonNull
    @Override
    public LoginAttemptPolicy.State load(@NonNull String key) {
        return new LoginAttemptPolicy.State(prefs.getInt(key + ".failed", 0), prefs.getLong(key + ".until", 0));
    }

    @Override
    public void save(@NonNull String key, @NonNull LoginAttemptPolicy.State state) {
        prefs.edit().putInt(key + ".failed", state.failed).putLong(key + ".until", state.lockedUntilMillis).apply();
    }

    @Override
    public void clear(@NonNull String key) {
        prefs.edit().remove(key + ".failed").remove(key + ".until").apply();
    }
}
