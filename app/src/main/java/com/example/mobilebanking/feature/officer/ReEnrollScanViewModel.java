package com.example.mobilebanking.feature.officer;

import android.graphics.Bitmap;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.data.face.FacePipeline;
import com.example.mobilebanking.data.face.MlKitFaceDetector;
import com.example.mobilebanking.domain.face.EmbeddingAverager;
import com.example.mobilebanking.domain.face.FaceFrame;
import com.example.mobilebanking.domain.face.LivenessAction;
import com.example.mobilebanking.domain.face.LivenessFlow;
import com.example.mobilebanking.domain.face.LivenessPlan;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Quét khuôn mặt để cán bộ đăng ký lại cho khách (Figma Section 09): liveness hai thử thách ngẫu nhiên rồi chụp
 * {@link #FRAMES_TO_AVERAGE} khung thẳng mặt cách nhau, gộp vector bằng trung bình rồi chuẩn hóa (ổn định hơn một khung).
 * Chỉ ảnh mặt đầu tiên được nén JPEG để lưu; mọi bitmap khác bị hủy ngay. Kết quả giao cho màn quét đúng một lần.
 */
public class ReEnrollScanViewModel extends ViewModel {

    public enum Phase { LIVENESS, CAPTURING, DONE, PROBLEM }

    public enum Problem { NONE, TIMED_OUT, MULTIPLE_FACES, NO_FACE, MODEL_UNAVAILABLE }

    /** Kết quả quét: vector đã gộp, ảnh mặt nén Base64 và phiên bản model sinh vector. */
    public static final class Captured {
        @NonNull
        public final float[] embedding;
        @Nullable
        public final String faceJpegBase64;
        @NonNull
        public final String modelVersion;

        Captured(@NonNull float[] embedding, @Nullable String faceJpegBase64, @NonNull String modelVersion) {
            this.embedding = embedding;
            this.faceJpegBase64 = faceJpegBase64;
            this.modelVersion = modelVersion;
        }
    }

    public static final class State {
        @NonNull
        public final Phase phase;
        @NonNull
        public final List<LivenessAction> challenges;
        public final int rowsDone;
        public final int framesCaptured;
        @NonNull
        public final Problem problem;

        State(@NonNull Phase phase, @NonNull List<LivenessAction> challenges, int rowsDone, int framesCaptured,
              @NonNull Problem problem) {
            this.phase = phase;
            this.challenges = challenges;
            this.rowsDone = rowsDone;
            this.framesCaptured = framesCaptured;
            this.problem = problem;
        }
    }

    public static final int FRAMES_TO_AVERAGE = 3;
    private static final long MIN_FRAME_GAP_MS = 250L;
    private static final int JPEG_QUALITY = 85;

    private final FacePipeline pipeline;
    private final MlKitFaceDetector frameDetector;
    private final Random random = new Random();
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final Object lock = new Object();

    private LivenessFlow flow;
    private Phase phase = Phase.LIVENESS;
    private Problem problem = Problem.NONE;
    private final List<float[]> embeddings = new ArrayList<>();
    private String jpeg;
    private long lastCaptureMs = -MIN_FRAME_GAP_MS;
    private Captured captured;
    private boolean consumed;

    public ReEnrollScanViewModel(@NonNull FacePipeline pipeline, @NonNull MlKitFaceDetector frameDetector) {
        this.pipeline = pipeline;
        this.frameDetector = frameDetector;
        restart();
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    /** Làm lại từ đầu với thử thách mới (sau lỗi hoặc khi cán bộ bấm quét lại). */
    public void restart() {
        synchronized (lock) {
            flow = new LivenessFlow(LivenessPlan.pick(random));
            phase = Phase.LIVENESS;
            problem = Problem.NONE;
            embeddings.clear();
            jpeg = null;
            captured = null;
            consumed = false;
            lastCaptureMs = -MIN_FRAME_GAP_MS;
        }
        publish();
    }

    /** Lấy kết quả đúng một lần; null nếu chưa xong hoặc đã lấy. */
    @Nullable
    public Captured consumeCaptured() {
        synchronized (lock) {
            if (captured == null || consumed) {
                return null;
            }
            consumed = true;
            return captured;
        }
    }

    /** Gọi từ luồng phân tích của camera với mỗi khung hình thẳng đứng. */
    public void onCameraFrame(@NonNull Bitmap upright, long timestampMs) {
        synchronized (lock) {
            if (phase != Phase.LIVENESS && phase != Phase.CAPTURING) {
                return;
            }
        }
        MlKitFaceDetector.Detected detected = frameDetector.detect(upright, timestampMs);
        FaceFrame frame = detected.toFrame();
        boolean capture = false;
        synchronized (lock) {
            if (phase != Phase.LIVENESS && phase != Phase.CAPTURING) {
                return;
            }
            switch (flow.onFrame(frame, detected.faces.size())) {
                case CAPTURE_NOW:
                    capture = timestampMs - lastCaptureMs >= MIN_FRAME_GAP_MS;
                    phase = Phase.CAPTURING;
                    break;
                case TIMED_OUT:
                    fail(Problem.TIMED_OUT);
                    break;
                case NO_STILL_FACE:
                    fail(Problem.NO_FACE);
                    break;
                default:
                    break;
            }
        }
        if (capture) {
            capture(upright, detected, timestampMs);
        }
        publish();
    }

    private void fail(@NonNull Problem reason) {
        problem = reason;
        phase = Phase.PROBLEM;
        embeddings.clear();
        jpeg = null;
    }

    private void capture(@NonNull Bitmap upright, @NonNull MlKitFaceDetector.Detected detected, long timestampMs) {
        FacePipeline.Result result = pipeline.process(upright, detected, 0);
        Problem failure = Problem.NONE;
        float[] embedding = null;
        String firstJpeg = null;
        try {
            switch (result.status) {
                case OK:
                    embedding = result.embedding;
                    synchronized (lock) {
                        if (embeddings.isEmpty() && result.aligned != null) {
                            firstJpeg = toJpegBase64(result.aligned);
                        }
                    }
                    break;
                case MULTIPLE_FACES:
                    failure = Problem.MULTIPLE_FACES;
                    break;
                case MODEL_UNAVAILABLE:
                    failure = Problem.MODEL_UNAVAILABLE;
                    break;
                default:
                    failure = Problem.NO_FACE;
                    break;
            }
        } finally {
            if (result.aligned != null) {
                result.aligned.recycle();
            }
        }
        synchronized (lock) {
            if (embedding == null) {
                fail(failure);
                return;
            }
            embeddings.add(embedding);
            lastCaptureMs = timestampMs;
            if (firstJpeg != null) {
                jpeg = firstJpeg;
            }
            if (embeddings.size() >= FRAMES_TO_AVERAGE) {
                captured = new Captured(EmbeddingAverager.average(embeddings), jpeg,
                        pipeline.getEmbedder().modelVersion());
                embeddings.clear();
                phase = Phase.DONE;
            }
        }
    }

    @Nullable
    private static String toJpegBase64(@NonNull Bitmap face) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!face.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
            return null;
        }
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    private void publish() {
        State snapshot;
        synchronized (lock) {
            snapshot = new State(phase, flow == null ? Collections.<LivenessAction>emptyList() : flow.getChallenges(),
                    flow == null ? 0 : flow.rowsDone(), embeddings.size(), problem);
        }
        state.postValue(snapshot);
    }

    @Override
    protected void onCleared() {
        synchronized (lock) {
            embeddings.clear();
            captured = null;
        }
        frameDetector.close();
    }
}
