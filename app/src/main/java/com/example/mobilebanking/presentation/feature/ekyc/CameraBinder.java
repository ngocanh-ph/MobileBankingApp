package com.example.mobilebanking.presentation.feature.ekyc;

import com.example.mobilebanking.R;
import com.example.mobilebanking.presentation.common.util.MavToast;
import android.content.Context;
import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.DynamicRange;
import androidx.camera.core.Preview;
import androidx.camera.core.UseCase;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.snackbar.Snackbar;
import com.google.common.util.concurrent.ListenableFuture;

/**
 * Điểm vào duy nhất để mở camera cho cả 4 màn (quét mặt chuyển tiền, Officer đăng ký mặt, chụp CCCD, eKYC Lab).
 * Ép Preview về SDR để thiết bị/emulator báo profile HDR lạ (vd 8192) không làm CameraX ném lỗi, và gom mọi lỗi
 * mở camera về một callback để màn hiển thị thông báo kèm nút "Thử lại" thay vì crash.
 */
public final class CameraBinder {

    interface Callback {
        /** Đã bind xong, chạy ở luồng chính. */
        void onBound(@NonNull ProcessCameraProvider provider);

        /** Mở camera thất bại, chạy ở luồng chính. */
        void onError(@NonNull String message);
    }

    private static final String TAG = "MAV_CAMERA";

    private CameraBinder() {
    }

    /** Preview đã ép SDR và gắn sẵn surface của {@code previewView}. */
    @NonNull
    static Preview newPreview(@NonNull PreviewView previewView) {
        Preview preview = new Preview.Builder().setDynamicRange(DynamicRange.SDR).build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        return preview;
    }

    /**
     * Lấy provider rồi gọi {@code useCases} để dựng các use case và bind vào vòng đời. {@code isClosed} cho phép
     * controller hủy giữa chừng khi màn đã thoát. Mọi ngoại lệ (kể cả RuntimeException của CameraX) đi vào onError.
     */
    static void bind(@NonNull Context context, @NonNull LifecycleOwner owner, boolean front,
                     @NonNull java.util.function.BooleanSupplier isClosed, @NonNull UseCaseFactory useCases,
                     @NonNull Callback callback) {
        Context app = context.getApplicationContext();
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(app);
        future.addListener(() -> {
            try {
                if (isClosed.getAsBoolean()) {
                    return;
                }
                ProcessCameraProvider provider = future.get();
                UseCase[] cases = useCases.create();
                CameraSelector selector = front ? CameraSelector.DEFAULT_FRONT_CAMERA
                        : CameraSelector.DEFAULT_BACK_CAMERA;
                provider.unbindAll();
                provider.bindToLifecycle(owner, selector, cases);
                callback.onBound(provider);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail(callback, e);
            } catch (Exception e) {
                fail(callback, e);
            }
        }, ContextCompat.getMainExecutor(app));
    }

    private static void fail(@NonNull Callback callback, @NonNull Exception e) {
        Log.w(TAG, "Không mở được camera", e);
        Throwable cause = e.getCause() != null ? e.getCause() : e;
        String message = cause.getMessage();
        callback.onError(message == null || message.isEmpty() ? "Không mở được camera" : message);
    }

    /** Dựng use case ngay trước khi bind (chạy ở luồng chính). */
    interface UseCaseFactory {
        @NonNull
        UseCase[] create();
    }

    /** Snackbar lỗi camera có nút "Thử lại"; {@code retry} null thì chỉ báo lỗi. */
    public static void showError(@Nullable View root, @NonNull String message, @Nullable Runnable retry) {
        if (root == null) {
            return;
        }
        Snackbar bar = MavToast.make(root, message, Snackbar.LENGTH_INDEFINITE);
        if (retry != null) {
            bar.setAction(R.string.camera_retry, v -> retry.run());
        }
        bar.show();
    }
}
