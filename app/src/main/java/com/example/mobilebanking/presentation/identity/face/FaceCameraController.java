package com.example.mobilebanking.presentation.identity.face;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.util.Log;
import android.util.Size;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.core.UseCase;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.lifecycle.LifecycleOwner;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * CameraX: xem trước và phân tích từng khung hình. Mỗi khung được đổi thành Bitmap thẳng đứng (đã xoay theo cảm biến)
 * rồi đưa cho {@link FrameListener} ở luồng phân tích; sau khi listener trả về, bitmap bị recycle, nên listener muốn
 * giữ lại phải tự sao chép. Controller không lưu khung hình nào.
 */
public final class FaceCameraController {

    /** Nhận khung hình ở luồng phân tích (không phải luồng chính). */
    public interface FrameListener {
        void onFrame(@NonNull Bitmap upright, long timestampMs);
    }

    public interface ErrorListener {
        void onError(@NonNull String message);
    }

    private static final String TAG = "MAV_FACE";
    private static final Size ANALYSIS_SIZE = new Size(640, 480);

    private final Context context;
    private final boolean front;
    private final ExecutorService analysisExecutor = Executors.newSingleThreadExecutor();
    private ProcessCameraProvider provider;
    private volatile FrameListener listener;
    private volatile boolean closed;

    public FaceCameraController(@NonNull Context context, boolean front) {
        this.context = context.getApplicationContext();
        this.front = front;
    }

    public boolean isFront() {
        return front;
    }

    public void setFrameListener(FrameListener listener) {
        this.listener = listener;
    }

    /** Gắn camera vào vòng đời của {@code owner} và hiển thị lên {@code previewView}. */
    public void start(@NonNull LifecycleOwner owner, @NonNull PreviewView previewView, @NonNull ErrorListener errors) {
        CameraBinder.bind(context, owner, front, () -> closed, () -> {
            Preview preview = CameraBinder.newPreview(previewView);
            ImageAnalysis analysis = new ImageAnalysis.Builder()
                    .setResolutionSelector(new ResolutionSelector.Builder()
                            .setResolutionStrategy(new ResolutionStrategy(ANALYSIS_SIZE,
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                            .build())
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build();
            analysis.setAnalyzer(analysisExecutor, image -> {
                try {
                    FrameListener l = listener;
                    if (l == null || closed) {
                        return;
                    }
                    Bitmap raw = image.toBitmap();
                    Bitmap upright = raw;
                    int rotation = image.getImageInfo().getRotationDegrees();
                    if (rotation != 0) {
                        Matrix m = new Matrix();
                        m.postRotate(rotation);
                        upright = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), m, false);
                        raw.recycle();
                    }
                    try {
                        l.onFrame(upright, System.currentTimeMillis());
                    } finally {
                        upright.recycle();
                    }
                } catch (RuntimeException e) {
                    Log.w(TAG, "Lỗi xử lý khung hình", e);
                } finally {
                    image.close();
                }
            });
            return new UseCase[]{preview, analysis};
        }, new CameraBinder.Callback() {
            @Override
            public void onBound(@NonNull ProcessCameraProvider p) {
                provider = p;
            }

            @Override
            public void onError(@NonNull String message) {
                errors.onError(message);
            }
        });
    }

    /** Gỡ camera và dừng luồng phân tích. */
    public void stop() {
        closed = true;
        listener = null;
        if (provider != null) {
            provider.unbindAll();
        }
        analysisExecutor.shutdown();
    }
}
