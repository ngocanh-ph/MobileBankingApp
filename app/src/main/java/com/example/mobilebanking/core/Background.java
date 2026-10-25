package com.example.mobilebanking.core;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Chạy việc chờ mạng (use case gọi Firebase đồng bộ) ở luồng nền rồi trả kết quả về luồng chính. Dùng cho màn hình chưa
 * có ViewModel riêng mà vẫn gọi use case trực tiếp; ngoại lệ không được nuốt mà chuyển cho {@code onError}.
 */
public final class Background {

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Background() {
    }

    public static <T> void run(@NonNull Supplier<T> work, @NonNull Consumer<T> onResult,
                               @NonNull Consumer<RuntimeException> onError) {
        EXECUTOR.execute(() -> {
            try {
                T result = work.get();
                MAIN.post(() -> onResult.accept(result));
            } catch (RuntimeException e) {
                MAIN.post(() -> onError.accept(e));
            }
        });
    }
}
