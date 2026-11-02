package com.example.mobilebanking.data.identity;

import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.identity.FaceFrame;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * ML Kit Face Detection bản bundled (model nằm trong APK, chạy offline, ảnh không rời máy). Gọi {@link #detect} ở
 * luồng nền: hàm chờ kết quả đồng bộ. Ảnh đưa vào phải đã xoay thẳng đứng (rotation 0).
 */
public final class MlKitFaceDetector {

    /** Mặt nhỏ hơn tỉ lệ này so với cạnh ngắn của ảnh bị bỏ qua (người đứng quá xa). */
    private static final float MIN_FACE_SIZE = 0.25f;

    private final FaceDetector detector;

    /**
     * @param accurate true cho ảnh tĩnh (chụp enroll, so khớp); false cho từng khung hình liveness cần nhanh.
     */
    public MlKitFaceDetector(boolean accurate) {
        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(accurate ? FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE
                        : FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(MIN_FACE_SIZE)
                .build();
        detector = FaceDetection.getClient(options);
    }

    /** Kết quả phát hiện của một ảnh. */
    public static final class Detected {
        public final long timestampMs;
        @NonNull
        public final List<Face> faces;

        Detected(long timestampMs, @NonNull List<Face> faces) {
            this.timestampMs = timestampMs;
            this.faces = faces;
        }

        /** Mặt lớn nhất, hoặc null khi không có mặt nào. */
        @Nullable
        public Face largest() {
            Face best = null;
            int bestArea = -1;
            for (Face f : faces) {
                int area = f.getBoundingBox().width() * f.getBoundingBox().height();
                if (area > bestArea) {
                    best = f;
                    bestArea = area;
                }
            }
            return best;
        }

        /** Chỉ số cho máy trạng thái liveness (chỉ xét mặt lớn nhất). */
        @NonNull
        public FaceFrame toFrame() {
            Face face = largest();
            if (face == null) {
                return FaceFrame.noFace(timestampMs);
            }
            return new FaceFrame(timestampMs, true, prob(face.getLeftEyeOpenProbability()),
                    prob(face.getRightEyeOpenProbability()), prob(face.getSmilingProbability()),
                    face.getHeadEulerAngleY());
        }

        private static float prob(@Nullable Float value) {
            return value == null ? FaceFrame.UNKNOWN : value;
        }
    }

    /** Phát hiện mặt trong ảnh thẳng đứng. Ném IllegalStateException nếu ML Kit lỗi. */
    @NonNull
    public Detected detect(@NonNull Bitmap upright, long timestampMs) {
        try {
            List<Face> faces = Tasks.await(detector.process(InputImage.fromBitmap(upright, 0)));
            return new Detected(timestampMs, faces);
        } catch (ExecutionException e) {
            throw new IllegalStateException("ML Kit phát hiện mặt lỗi", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị ngắt khi phát hiện mặt", e);
        }
    }

    public void close() {
        detector.close();
    }
}
