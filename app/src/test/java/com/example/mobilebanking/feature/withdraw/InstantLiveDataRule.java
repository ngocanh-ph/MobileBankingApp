package com.example.mobilebanking.feature.withdraw;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;

import org.junit.rules.TestWatcher;
import org.junit.runner.Description;

/**
 * Cho LiveData chạy được trong test JVM (không có Looper): coi mọi luồng là luồng chính và chạy {@code postValue} ngay.
 * Cùng việc với InstantTaskExecutorRule của androidx.arch.core:core-testing, viết lại ở đây để không thêm dependency.
 */
final class InstantLiveDataRule extends TestWatcher {

    @Override
    protected void starting(Description description) {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override
            public void executeOnDiskIO(@NonNull Runnable runnable) {
                runnable.run();
            }

            @Override
            public void postToMainThread(@NonNull Runnable runnable) {
                runnable.run();
            }

            @Override
            public boolean isMainThread() {
                return true;
            }
        });
    }

    @Override
    protected void finished(Description description) {
        ArchTaskExecutor.getInstance().setDelegate(null);
    }
}
