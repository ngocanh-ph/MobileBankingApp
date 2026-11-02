package com.example.mobilebanking.presentation.identity.face;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.core.UseCase;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.example.mobilebanking.domain.rules.identity.IdImageSizing;

import java.io.ByteArrayOutputStream;

/**
 * CameraX camera sau cho chụp giấy tờ (CCCD): xem trước và chụp MỘT ảnh tĩnh, thu nhỏ rồi nén JPEG Base64 để lưu kyc.
 * Không OCR, không phân tích khung hình. Ảnh chỉ nằm trong bộ nhớ; không ghi ra bộ nhớ ngoài hay thư viện ảnh.
 */
public final class DocumentCameraController {

    /** Kết quả chụp, gọi ở luồng chính. */
    public interface CaptureListener {
        void onCaptured(@NonNull String jpegBase64);

        void onError(@NonNull String message);
    }

    private static final String TAG = "MAV_ID_CAMERA";

    private final Context context;
    private ProcessCameraProvider provider;
    private ImageCapture imageCapture;
    private boolean closed;

    public DocumentCameraController(@NonNull Context context) {
        this.context = context.getApplicationContext();
    }

    /** Gắn camera sau vào vòng đời của {@code owner} và hiển thị lên {@code previewView}. */
    public void start(@NonNull LifecycleOwner owner, @NonNull PreviewView previewView,
                      @NonNull CaptureListener errors) {
        CameraBinder.bind(context, owner, false, () -> closed, () -> {
            Preview preview = CameraBinder.newPreview(previewView);
            imageCapture = new ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build();
            return new UseCase[]{preview, imageCapture};
        }, new CameraBinder.Callback() {
            @Override
            public void onBound(@NonNull ProcessCameraProvider p) {
                provider = p;
            }

            @Override
            public void onError(@NonNull String message) {
                imageCapture = null;
                errors.onError(message);
            }
        });
    }

    public boolean isReady() {
        return imageCapture != null && !closed;
    }

    /** Chụp một ảnh; kết quả (hoặc lỗi) trả về luồng chính. */
    public void capture(@NonNull CaptureListener listener) {
        ImageCapture capture = imageCapture;
        if (capture == null || closed) {
            listener.onError("Camera chưa sẵn sàng");
            return;
        }
        capture.takePicture(ContextCompat.getMainExecutor(context), new ImageCapture.OnImageCapturedCallback() {
            @Override
            public void onCaptureSuccess(@NonNull ImageProxy image) {
                try {
                    listener.onCaptured(encode(image));
                } catch (RuntimeException e) {
                    Log.w(TAG, "Không nén được ảnh", e);
                    listener.onError("Không xử lý được ảnh vừa chụp");
                } finally {
                    image.close();
                }
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                Log.w(TAG, "Chụp thất bại", exception);
                listener.onError(exception.getMessage() == null ? "Chụp thất bại" : exception.getMessage());
            }
        });
    }

    /** Xoay thẳng đứng, thu nhỏ theo {@link IdImageSizing}, nén JPEG rồi Base64 (không xuống dòng). */
    @NonNull
    private static String encode(@NonNull ImageProxy image) {
        Bitmap raw = image.toBitmap();
        Bitmap upright = raw;
        int rotation = image.getImageInfo().getRotationDegrees();
        if (rotation != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotation);
            upright = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), matrix, false);
            raw.recycle();
        }
        int[] size = IdImageSizing.fit(upright.getWidth(), upright.getHeight());
        Bitmap scaled = upright;
        if (size[0] != upright.getWidth() || size[1] != upright.getHeight()) {
            scaled = Bitmap.createScaledBitmap(upright, size[0], size[1], true);
            upright.recycle();
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, IdImageSizing.JPEG_QUALITY, out);
            return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
        } finally {
            scaled.recycle();
        }
    }

    /** Gỡ camera. */
    public void stop() {
        closed = true;
        if (provider != null) {
            provider.unbindAll();
        }
    }
}
