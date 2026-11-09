package com.example.mobilebanking.common;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.BuildConfig;

import java.util.function.Consumer;

/**
 * Log tập trung cho chuỗi xác minh PIN/OTP và khóa tài khoản (tag {@value #TAG}, chỉ build debug). Mọi điểm xác minh ghi
 * qua đây để đọc một dòng thấy đủ: màn nào, đúng hay sai, bộ đếm trước/sau, ngưỡng và nguồn ngưỡng, lockedUntil, có ghi
 * Firestore không. Lọc logcat bằng {@code adb logcat -s MAV_LOCK}.
 */
public final class MavLock {

    public static final String TAG = "MAV_LOCK";

    private static final ThreadLocal<String> SCREEN = new ThreadLocal<>();
    private static volatile Consumer<String> sink;

    private MavLock() {
    }

    /** Màn đang gọi xác minh (theo luồng hiện tại); gọi ngay trước lời gọi manager, kể cả trong lambda chạy nền. */
    public static void screen(@Nullable String name) {
        SCREEN.set(name);
    }

    @NonNull
    public static String currentScreen() {
        String name = SCREEN.get();
        return name == null ? "?" : name;
    }

    public static void d(@NonNull String message) {
        Consumer<String> target = sink;
        if (target != null) {
            target.accept(message);
        }
        if (!BuildConfig.DEBUG) {
            return;
        }
        try {
            Log.d(TAG, message);
        } catch (RuntimeException ignored) {
            // JUnit thuần Java: android.util.Log chưa được mock
        }
    }

    /** Test: nhận mọi dòng log để kiểm chứng; truyền null để gỡ. */
    public static void setSink(@Nullable Consumer<String> newSink) {
        sink = newSink;
    }
}
