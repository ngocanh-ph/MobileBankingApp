package com.example.mobilebanking.testing;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.Resource;

import java.util.function.Supplier;

/** Giả lập độ trễ mạng của dữ liệu mock: phát LOADING rồi kết quả sau một khoảng ngắn. */
final class MockAsync {

    static final long LATENCY_MS = 300;

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    private MockAsync() {
    }

    @NonNull
    static <T> LiveData<Resource<T>> run(@NonNull Supplier<Resource<T>> work) {
        MutableLiveData<Resource<T>> live = new MutableLiveData<>(Resource.loading());
        HANDLER.postDelayed(() -> live.setValue(work.get()), LATENCY_MS);
        return live;
    }
}
