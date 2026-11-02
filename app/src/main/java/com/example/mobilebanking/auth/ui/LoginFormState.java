package com.example.mobilebanking.auth.ui;

import androidx.annotation.Nullable;

import com.example.mobilebanking.common.domain.ValidationError;

/** Kết quả kiểm tra form đăng nhập: lỗi từng ô (null = hợp lệ). */
public final class LoginFormState {

    @Nullable
    public final ValidationError loginIdError;
    @Nullable
    public final ValidationError passwordError;

    public LoginFormState(@Nullable ValidationError loginIdError, @Nullable ValidationError passwordError) {
        this.loginIdError = loginIdError;
        this.passwordError = passwordError;
    }

    public boolean isValid() {
        return loginIdError == null && passwordError == null;
    }
}
