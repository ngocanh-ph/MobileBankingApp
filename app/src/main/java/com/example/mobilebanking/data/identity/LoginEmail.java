package com.example.mobilebanking.data.identity;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.identity.AuthValidator;

import java.util.Locale;

/**
 * Quy ước email giả cho Firebase Auth Email/Password: khách đăng nhập bằng số điện thoại (cán bộ bằng tên đăng nhập),
 * nên email là "<sđt>@mavbank.app". Domain này không có hộp thư thật: không dùng được "quên mật khẩu" qua email.
 */
public final class LoginEmail {

    public static final String DOMAIN = "mavbank.app";

    private LoginEmail() {
    }

    /** "0901 234 567" thành "0901234567@mavbank.app"; tên đăng nhập cán bộ được hạ chữ thường. */
    @NonNull
    public static String fromLoginId(@NonNull String loginId) {
        return AuthValidator.normalizeLoginId(loginId).toLowerCase(Locale.ROOT) + "@" + DOMAIN;
    }

    /** CCCD (12 số) không ánh xạ được sang email, nên Firebase chỉ cho đăng nhập bằng số điện thoại hoặc tên cán bộ. */
    public static boolean isSupportedLoginId(@NonNull String loginId) {
        String id = AuthValidator.normalizeLoginId(loginId);
        return !(id.length() == 12 && id.chars().allMatch(Character::isDigit));
    }
}
