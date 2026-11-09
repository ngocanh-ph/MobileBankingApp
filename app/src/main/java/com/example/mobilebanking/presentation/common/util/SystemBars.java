package com.example.mobilebanking.presentation.common.util;

import android.app.Activity;
import android.view.View;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/** Tiện ích xử lý edge-to-edge: đệm theo thanh hệ thống/bàn phím và đổi màu icon status bar. */
public final class SystemBars {

    private SystemBars() {
    }

    /**
     * Cộng thêm inset của status bar, navigation bar và bàn phím vào padding sẵn có của view gốc.
     * Mỗi Fragment gọi cho view gốc để nền vẫn tràn viền còn nội dung không bị che.
     */
    public static void applyInsetsPadding(@NonNull View root) {
        applyInsetsPadding(root, true, true);
    }

    /**
     * Như trên nhưng chọn cạnh trên/dưới áp inset. Dùng khi nền phải tràn qua status bar
     * (ví dụ header tím của Home chỉ cộng inset ở view nội dung bên trong).
     */
    public static void applyInsetsPadding(@NonNull View root, boolean applyTop, boolean applyBottom) {
        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(left + bars.left, top + (applyTop ? bars.top : 0), right + bars.right,
                    bottom + (applyBottom ? Math.max(bars.bottom, ime.bottom) : 0));
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    /** true = icon tối (nền sáng), false = icon sáng (nền tím/tối). */
    public static void setLightStatusBar(@NonNull Activity activity, boolean light) {
        Window window = activity.getWindow();
        WindowCompat.getInsetsController(window, window.getDecorView()).setAppearanceLightStatusBars(light);
    }
}
