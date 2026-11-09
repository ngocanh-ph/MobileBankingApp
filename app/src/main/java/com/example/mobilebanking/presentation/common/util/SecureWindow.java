package com.example.mobilebanking.presentation.common.util;

import android.app.Activity;
import android.view.WindowManager;

import androidx.annotation.NonNull;

/**
 * Bật/tắt FLAG_SECURE cho cửa sổ: chặn chụp màn hình, quay màn hình và ảnh xem trước ở Recents.
 * Dùng cho màn có PIN và OTP (xem mục T11 trong tài liệu bảo mật).
 */
public final class SecureWindow {

    private SecureWindow() {
    }

    public static void enable(@NonNull Activity activity) {
        activity.getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);
    }

    public static void disable(@NonNull Activity activity) {
        activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
}
