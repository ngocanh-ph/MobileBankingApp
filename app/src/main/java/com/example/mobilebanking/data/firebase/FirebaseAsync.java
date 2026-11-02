package com.example.mobilebanking.data.firebase;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.Resource;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/** Chạy tác vụ Firebase đồng bộ ở luồng nền và phát LOADING rồi SUCCESS hoặc ERROR, giống hợp đồng của các Repository. */
public final class FirebaseAsync {

    public static final String MSG_NETWORK = "Không kết nối được máy chủ. Kiểm tra mạng và thử lại.";

    private static final String TAG = "FirebaseAsync";
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();

    private FirebaseAsync() {
    }

    @NonNull
    public static <T> LiveData<Resource<T>> run(@NonNull Supplier<Resource<T>> work) {
        MutableLiveData<Resource<T>> live = new MutableLiveData<>(Resource.loading());
        EXECUTOR.execute(() -> {
            Resource<T> result;
            try {
                result = work.get();
            } catch (RuntimeException e) {
                Log.w(TAG, "Tác vụ Firebase lỗi", e);
                result = Resource.error(MSG_NETWORK);
            }
            live.postValue(result);
        });
        return live;
    }

    /** Chạy một việc không cần kết quả (ghi nền); lỗi chỉ được ghi log. */
    static void fireAndForget(@NonNull Runnable work) {
        EXECUTOR.execute(() -> {
            try {
                work.run();
            } catch (RuntimeException e) {
                Log.w(TAG, "Ghi nền lỗi", e);
            }
        });
    }
}
