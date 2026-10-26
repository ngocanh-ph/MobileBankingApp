package com.example.mobilebanking.feature.ekyc;

import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.data.face.FacePipeline;
import com.example.mobilebanking.data.face.MlKitFaceDetector;
import com.example.mobilebanking.domain.face.FaceFrame;
import com.example.mobilebanking.domain.face.FaceMath;
import com.example.mobilebanking.domain.face.ImageNormalization;
import com.example.mobilebanking.domain.face.LabMeasurement;
import com.example.mobilebanking.domain.face.LabReport;
import com.example.mobilebanking.domain.face.LivenessAction;
import com.example.mobilebanking.domain.face.LivenessSession;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * eKYC Lab (chỉ bản debug): chụp từng cặp ảnh, đo cosine và thời gian suy luận, người đo gán nhãn cùng người hoặc khác người
 * rồi chụp cặp kế tiếp; bảng số đo xuất ra CSV; chạy thử liveness. Để nhóm đo
 * ngưỡng bằng máy thật. Mọi xử lý trên máy; ảnh chỉ nằm trong bộ nhớ của màn này và bị hủy khi thoát.
 */
public class EkycLabViewModel extends ViewModel {

    /** Ảnh chụp thất bại vì sao. */
    public enum CaptureProblem {
        NONE,
        NO_FACE,
        MULTIPLE_FACES
    }

    /** Ảnh chụp bất biến cho UI. */
    public static final class State {
        public final boolean modelReady;
        public final String modelVersion;
        public final double threshold;
        public final boolean capturePending;
        public final CaptureProblem problem;
        @Nullable
        public final Bitmap faceA;
        @Nullable
        public final Bitmap faceB;
        public final List<LabMeasurement> measurements;
        /** Điểm cosine của cặp vừa chụp đang chờ người đo chọn nhãn; null nếu chưa đủ hai ảnh. */
        @Nullable
        public final Double pendingScore;
        public final ImageNormalization normalization;
        @Nullable
        public final LivenessAction action;
        @Nullable
        public final LivenessSession.State livenessState;
        public final int livenessStep;
        public final int livenessTotal;
        public final long remainingMs;
        public final boolean hasFace;
        public final FaceFrame lastFrame;

        State(boolean modelReady, String modelVersion, double threshold, boolean capturePending, CaptureProblem problem,
              @Nullable Bitmap faceA, @Nullable Bitmap faceB, List<LabMeasurement> measurements,
              @Nullable Double pendingScore, ImageNormalization normalization,
              @Nullable LivenessAction action, @Nullable LivenessSession.State livenessState, int livenessStep,
              int livenessTotal, long remainingMs, boolean hasFace, FaceFrame lastFrame) {
            this.modelReady = modelReady;
            this.modelVersion = modelVersion;
            this.threshold = threshold;
            this.capturePending = capturePending;
            this.problem = problem;
            this.faceA = faceA;
            this.faceB = faceB;
            this.measurements = measurements;
            this.pendingScore = pendingScore;
            this.normalization = normalization;
            this.action = action;
            this.livenessState = livenessState;
            this.livenessStep = livenessStep;
            this.livenessTotal = livenessTotal;
            this.remainingMs = remainingMs;
            this.hasFace = hasFace;
            this.lastFrame = lastFrame;
        }
    }

    private final FacePipeline pipeline;
    private final MlKitFaceDetector frameDetector;
    private final double threshold;
    private final Random random = new Random();
    private final AtomicBoolean capturePending = new AtomicBoolean(false);
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final Object lock = new Object();

    private float[] embeddingA;
    private Bitmap faceA;
    private Bitmap faceB;
    private CaptureProblem problem = CaptureProblem.NONE;
    private final List<LabMeasurement> measurements = new ArrayList<>();
    private Double pendingScore;
    private long pendingDetectMs;
    private long pendingEmbedMs;
    private String pendingNormalization = "";
    private LivenessSession session;
    private FaceFrame lastFrame = FaceFrame.noFace(0);
    private boolean hasFace;

    public EkycLabViewModel(@NonNull FacePipeline pipeline, @NonNull MlKitFaceDetector frameDetector,
                            double threshold) {
        this.pipeline = pipeline;
        this.frameDetector = frameDetector;
        this.threshold = FaceMath.sanitizeThreshold(threshold);
        publish();
    }

    public LiveData<State> getState() {
        return state;
    }

    /** Chụp ở khung hình kế tiếp: lần 1 lưu ảnh A, lần 2 lưu ảnh B và tính cosine. */
    public void requestCapture() {
        synchronized (lock) {
            if (faceA != null && faceB != null) {
                clearCaptures();
            }
            problem = CaptureProblem.NONE;
        }
        capturePending.set(true);
        publish();
    }

    /**
     * Ghi cặp vừa chụp với nhãn do người đo chọn rồi xóa hai ảnh để chụp cặp kế tiếp ngay (chụp liên tiếp nhiều cặp).
     * Không làm gì nếu chưa đủ hai ảnh.
     */
    public void labelPair(@NonNull LabMeasurement.Label label, @NonNull String note) {
        synchronized (lock) {
            if (pendingScore == null) {
                return;
            }
            measurements.add(new LabMeasurement(pendingScore, pendingDetectMs, pendingEmbedMs, label, threshold,
                    pendingNormalization, note.trim()));
            clearCaptures();
            problem = CaptureProblem.NONE;
        }
        publish();
    }

    /**
     * Đổi sang kiểu chuẩn hóa kế tiếp. Vector của ảnh A đã chụp tính theo kiểu cũ nên không so được với ảnh B mới:
     * hủy hai ảnh đang chụp dở, giữ nguyên bảng số đo.
     */
    public void cycleNormalization() {
        synchronized (lock) {
            pipeline.getEmbedder().setNormalization(pipeline.getEmbedder().getNormalization().next());
            clearCaptures();
            problem = CaptureProblem.NONE;
        }
        publish();
    }

    /** Nội dung CSV của mọi số đo đã gán nhãn (để ghi ra thư mục cache). */
    @NonNull
    public String exportCsv() {
        synchronized (lock) {
            return LabReport.csv(measurements, pipeline.getEmbedder().modelVersion());
        }
    }

    /** Hủy hai ảnh đã chụp để đo cặp mới; giữ nguyên bảng số đo. */
    public void resetCaptures() {
        synchronized (lock) {
            clearCaptures();
            problem = CaptureProblem.NONE;
        }
        publish();
    }

    public void startLiveness() {
        synchronized (lock) {
            session = new LivenessSession(LivenessSession.pick(random));
        }
        publish();
    }

    /** Gọi từ luồng phân tích của camera với mỗi khung hình. */
    public void onCameraFrame(@NonNull Bitmap upright, long timestampMs) {
        MlKitFaceDetector.Detected detected = frameDetector.detect(upright, timestampMs);
        synchronized (lock) {
            lastFrame = detected.toFrame();
            hasFace = lastFrame.faceFound;
            if (session != null && session.getState() == LivenessSession.State.RUNNING) {
                session.onFrame(lastFrame);
                session.onTick(timestampMs);
            }
        }
        if (capturePending.getAndSet(false)) {
            capture(upright);
        }
        publish();
    }

    private void capture(Bitmap upright) {
        FacePipeline.Result result = pipeline.process(upright);
        synchronized (lock) {
            switch (result.status) {
                case OK:
                    problem = CaptureProblem.NONE;
                    storeCapture(result);
                    break;
                case NO_FACE:
                    problem = CaptureProblem.NO_FACE;
                    break;
                case MULTIPLE_FACES:
                    problem = CaptureProblem.MULTIPLE_FACES;
                    break;
                default:
                    break;
            }
        }
    }

    private void storeCapture(FacePipeline.Result result) {
        if (faceA == null) {
            faceA = result.aligned;
            embeddingA = result.embedding;
            return;
        }
        faceB = result.aligned;
        pendingScore = FaceMath.cosine(embeddingA, result.embedding);
        pendingDetectMs = result.detectMs;
        pendingEmbedMs = result.embedMs;
        pendingNormalization = pipeline.getEmbedder().getNormalization().tag();
    }

    private void clearCaptures() {
        // Không recycle: UI có thể đang vẽ bitmap này; bỏ tham chiếu để GC thu hồi
        faceA = null;
        faceB = null;
        embeddingA = null;
        pendingScore = null;
    }

    private void publish() {
        State snapshot;
        synchronized (lock) {
            long now = System.currentTimeMillis();
            snapshot = new State(pipeline.getEmbedder().isAvailable(), pipeline.getEmbedder().modelVersion(),
                    threshold, capturePending.get(), problem, faceA, faceB,
                    Collections.unmodifiableList(new ArrayList<>(measurements)), pendingScore,
                    pipeline.getEmbedder().getNormalization(),
                    session == null ? null : session.getAction(), session == null ? null : session.getState(),
                    session == null ? 0 : session.getStep(), session == null ? 0 : session.getTotalSteps(),
                    session == null ? 0 : session.remainingMs(now), hasFace, lastFrame);
        }
        state.postValue(snapshot);
    }

    @Override
    protected void onCleared() {
        synchronized (lock) {
            clearCaptures();
        }
        frameDetector.close();
    }
}
