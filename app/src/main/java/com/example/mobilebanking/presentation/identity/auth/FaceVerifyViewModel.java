package com.example.mobilebanking.presentation.identity.auth;

import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.data.identity.FacePipeline;
import com.example.mobilebanking.data.identity.MlKitFaceDetector;
import com.example.mobilebanking.domain.rules.identity.FaceAttempts;
import com.example.mobilebanking.domain.model.identity.FaceFrame;
import com.example.mobilebanking.domain.rules.identity.FaceMatcher;
import com.example.mobilebanking.domain.model.identity.LivenessAction;
import com.example.mobilebanking.domain.rules.identity.LivenessFlow;
import com.example.mobilebanking.domain.rules.identity.LivenessPlan;
import com.example.mobilebanking.domain.usecase.identity.FaceVerifyUseCase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Xác thực khuôn mặt cho giao dịch lớn (Figma Section 03 và 09): kiểm tra khách đã có hồ sơ khuôn mặt, chạy liveness với
 * {@link LivenessPlan#CHALLENGE_COUNT} thử thách ngẫu nhiên, chụp một khung hình thẳng mặt SAU liveness, sinh vector và so
 * cosine với kyc/{uid}. Không lưu ảnh: bitmap căn chỉnh bị hủy ngay sau khi sinh vector. Bộ đếm lần sai thuộc về giao
 * dịch (do luồng nghiệp vụ giữ), VM chỉ ghi vào đó.
 */
public class FaceVerifyViewModel extends ViewModel {

    public enum Phase {
        /** Đang đọc hồ sơ khuôn mặt. */
        CHECKING,
        /** Khách chưa có hồ sơ dùng được (hoặc hồ sơ cũ khác model): không cho giao dịch lớn. */
        NOT_ENROLLED,
        /** Đang làm thử thách liveness hoặc chờ chụp khung thẳng mặt. */
        LIVENESS,
        /** Đang sinh vector và so khớp. */
        VERIFYING,
        MATCH,
        /** Không khớp, còn lượt thử. */
        MISMATCH,
        /** Không khớp và đã hết lượt: giao dịch phải bị hủy. */
        EXHAUSTED,
        /** Không chụp được khuôn mặt (hết giờ, nhiều mặt, mô hình thiếu): KHÔNG tính là một lần sai. */
        PROBLEM
    }

    public enum Problem { NONE, TIMED_OUT, MULTIPLE_FACES, NO_FACE, MODEL_UNAVAILABLE }

    /** Ảnh chụp trạng thái bất biến cho UI. */
    public static final class State {
        @NonNull
        public final Phase phase;
        /** Các thử thách đã chọn (đúng {@link LivenessPlan#CHALLENGE_COUNT} phần tử khi đang liveness). */
        @NonNull
        public final List<LivenessAction> challenges;
        /** Số hàng đã xong trong 3 hàng: nhìn thẳng, thử thách 1, thử thách 2. */
        public final int rowsDone;
        public final boolean waitingForStillFace;
        public final int remainingAttempts;
        @NonNull
        public final Problem problem;
        /** Hồ sơ khuôn mặt tạo bằng model khác (chỉ khi {@link Phase#NOT_ENROLLED}). */
        public final boolean staleEnrollment;

        State(@NonNull Phase phase, @NonNull List<LivenessAction> challenges, int rowsDone, boolean waitingForStillFace,
              int remainingAttempts, @NonNull Problem problem, boolean staleEnrollment) {
            this.phase = phase;
            this.challenges = challenges;
            this.rowsDone = rowsDone;
            this.waitingForStillFace = waitingForStillFace;
            this.remainingAttempts = remainingAttempts;
            this.problem = problem;
            this.staleEnrollment = staleEnrollment;
        }

        /** Camera chỉ cần chạy ở các pha này. */
        public boolean needsCamera() {
            return phase == Phase.LIVENESS || phase == Phase.VERIFYING;
        }
    }

    private final FacePipeline pipeline;
    private final MlKitFaceDetector frameDetector;
    private final FaceVerifyUseCase useCase;
    private final double threshold;
    private final Random random = new Random();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final Object lock = new Object();

    private String uid = "";
    private String txnId;
    private FaceAttempts attempts = new FaceAttempts();

    private Phase phase = Phase.CHECKING;
    private Problem problem = Problem.NONE;
    private boolean stale;
    private LivenessFlow flow = new LivenessFlow(Collections.<LivenessAction>emptyList());
    private boolean started;
    private boolean exhaustedHandled;

    public FaceVerifyViewModel(@NonNull FacePipeline pipeline, @NonNull MlKitFaceDetector frameDetector,
                               @NonNull FaceVerifyUseCase useCase, double threshold) {
        this.pipeline = pipeline;
        this.frameDetector = frameDetector;
        this.useCase = useCase;
        this.threshold = threshold;
        publish();
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    /** Gọi một lần khi màn mở (các lần xoay màn hình gọi lại thì bỏ qua). */
    public void start(@NonNull String uid, @Nullable String txnId, @NonNull FaceAttempts attempts) {
        synchronized (lock) {
            this.uid = uid;
            this.txnId = txnId;
            this.attempts = attempts;
            if (started) {
                return;
            }
            started = true;
            phase = Phase.CHECKING;
        }
        publish();
        io.execute(() -> {
            boolean enrolled = useCase.isEnrolled(uid);
            synchronized (lock) {
                if (enrolled) {
                    beginLiveness();
                } else {
                    phase = Phase.NOT_ENROLLED;
                }
            }
            publish();
        });
    }

    /** "Thử lại" sau khi không khớp hoặc không chụp được: làm lại liveness với thử thách mới. */
    public void retry() {
        synchronized (lock) {
            if (phase != Phase.MISMATCH && phase != Phase.PROBLEM) {
                return;
            }
            beginLiveness();
        }
        publish();
    }

    /** true đúng một lần khi vừa hết lượt, để luồng nghiệp vụ hủy giao dịch. */
    public boolean consumeExhausted() {
        synchronized (lock) {
            if (phase != Phase.EXHAUSTED || exhaustedHandled) {
                return false;
            }
            exhaustedHandled = true;
            return true;
        }
    }

    private void beginLiveness() {
        flow = new LivenessFlow(LivenessPlan.pick(random));
        problem = Problem.NONE;
        phase = Phase.LIVENESS;
    }

    /** Gọi từ luồng phân tích của camera với mỗi khung hình thẳng đứng. */
    public void onCameraFrame(@NonNull Bitmap upright, long timestampMs) {
        synchronized (lock) {
            if (phase != Phase.LIVENESS) {
                return;
            }
        }
        MlKitFaceDetector.Detected detected = frameDetector.detect(upright, timestampMs);
        FaceFrame frame = detected.toFrame();
        boolean capture = false;
        synchronized (lock) {
            if (phase != Phase.LIVENESS) {
                return;
            }
            capture = advanceLiveness(frame, detected.faces.size());
            if (capture) {
                phase = Phase.VERIFYING;
            }
        }
        publish();
        if (capture) {
            verify(upright, detected, timestampMs);
        }
    }

    /** Đẩy một khung hình qua trình tự liveness; true khi đã đến lúc chụp khung này. Gọi trong khóa. */
    private boolean advanceLiveness(@NonNull FaceFrame frame, int faceCount) {
        switch (flow.onFrame(frame, faceCount)) {
            case CAPTURE_NOW:
                return true;
            case TIMED_OUT:
                fail(Problem.TIMED_OUT);
                return false;
            case NO_STILL_FACE:
                fail(Problem.NO_FACE);
                return false;
            default:
                return false;
        }
    }

    private void fail(@NonNull Problem reason) {
        problem = reason;
        phase = Phase.PROBLEM;
    }

    private void verify(@NonNull Bitmap upright, @NonNull MlKitFaceDetector.Detected detected, long timestampMs) {
        FacePipeline.Result result = pipeline.process(upright, detected, 0);
        FaceMatcher.Outcome outcome = null;
        Problem failure = Problem.NONE;
        try {
            switch (result.status) {
                case OK:
                    outcome = useCase.check(uid, result.embedding, pipeline.getEmbedder().modelVersion(), threshold);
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
            // Không giữ ảnh nào sau khi sinh vector
            if (result.aligned != null) {
                result.aligned.recycle();
            }
        }
        boolean exhausted = false;
        synchronized (lock) {
            if (outcome == null) {
                fail(failure);
            } else if (outcome == FaceMatcher.Outcome.MATCH) {
                phase = Phase.MATCH;
            } else if (outcome == FaceMatcher.Outcome.NOT_ENROLLED || outcome == FaceMatcher.Outcome.MODEL_CHANGED) {
                stale = outcome == FaceMatcher.Outcome.MODEL_CHANGED;
                phase = Phase.NOT_ENROLLED;
            } else {
                exhausted = attempts.recordFailure();
                phase = exhausted ? Phase.EXHAUSTED : Phase.MISMATCH;
            }
        }
        if (exhausted) {
            useCase.recordExhausted(uid, txnId, attempts.failures());
        }
        publish();
    }

    private void publish() {
        State snapshot;
        synchronized (lock) {
            int rows = flow.rowsDone();
            if (phase == Phase.MATCH || phase == Phase.VERIFYING) {
                rows = 3;
            }
            snapshot = new State(phase, new ArrayList<>(flow.getChallenges()), rows,
                    phase == Phase.LIVENESS && flow.isWaitingForStillFace() && !flow.getChallenges().isEmpty(),
                    attempts.remaining(), problem, stale);
        }
        state.postValue(snapshot);
    }

    @Override
    protected void onCleared() {
        io.shutdown();
        frameDetector.close();
    }
}
