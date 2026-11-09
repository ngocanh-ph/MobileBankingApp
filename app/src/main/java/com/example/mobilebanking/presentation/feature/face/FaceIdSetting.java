package com.example.mobilebanking.presentation.feature.face;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.example.mobilebanking.app.ServiceLocator;

import java.util.function.Predicate;

/**
 * Đọc công tắc FaceID của khách (Cài đặt xác thực giao dịch) cho các luồng giao dịch. Chưa đăng nhập hoặc không đọc được
 * cài đặt thì coi như tắt (rơi về Smart OTP, an toàn hơn). Nguồn có thể thay khi test.
 */
public final class FaceIdSetting {

    private static volatile Predicate<String> source =
            userId -> ServiceLocator.securityPreferences().isFaceIdEnabled(userId);

    private FaceIdSetting() {
    }

    public static boolean isEnabled(@Nullable String userId) {
        if (userId == null) {
            return false;
        }
        try {
            return source.test(userId);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Thay nguồn đọc cài đặt (test); truyền null để về nguồn mặc định. */
    @VisibleForTesting
    public static void setSource(@Nullable Predicate<String> replacement) {
        source = replacement != null ? replacement
                : (@NonNull String userId) -> ServiceLocator.securityPreferences().isFaceIdEnabled(userId);
    }
}
