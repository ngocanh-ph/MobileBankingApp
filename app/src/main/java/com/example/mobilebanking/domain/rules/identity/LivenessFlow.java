package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.FaceFrame;
import com.example.mobilebanking.domain.model.identity.LivenessAction;
import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Trình tự liveness của một lần quét mặt (xác thực giao dịch hoặc cán bộ đăng ký): nhìn thẳng, lần lượt các thử thách
 * (mỗi thử thách là một {@link LivenessSession}), rồi chờ khung hình thẳng mặt để chụp. Thuần Java.
 */
public final class LivenessFlow {

    public enum Status {
        RUNNING,
        /** Liveness xong và khung này thẳng mặt, một mặt, mắt mở: chụp được. */
        CAPTURE_NOW,
        /** Một thử thách hết giờ. */
        TIMED_OUT,
        /** Liveness xong nhưng quá {@link #STILL_FACE_TIMEOUT_MS} chưa có khung thẳng mặt để chụp. */
        NO_STILL_FACE
    }

    /** Sau khi liveness xong, chờ tối đa chừng này để có khung thẳng mặt. */
    public static final long STILL_FACE_TIMEOUT_MS = 6_000L;

    private final List<LivenessAction> challenges;
    private boolean lookDone;
    private int challengeIndex;
    private LivenessSession session;
    private long stillFaceSinceMs = -1;

    public LivenessFlow(@NonNull List<LivenessAction> challenges) {
        this.challenges = Collections.unmodifiableList(new ArrayList<>(challenges));
    }

    @NonNull
    public List<LivenessAction> getChallenges() {
        return challenges;
    }

    /** Số hàng đã xong trong "nhìn thẳng" cộng các thử thách (0 đến {@code 1 + challenges.size()}). */
    public int rowsDone() {
        return lookDone ? 1 + challengeIndex : 0;
    }

    /** true khi mọi thử thách đã xong và đang chờ khung thẳng mặt để chụp. */
    public boolean isWaitingForStillFace() {
        return lookDone && challengeIndex >= challenges.size();
    }

    /** Một khung thẳng mặt dùng được để chụp: có đúng một mặt, quay không quá ngưỡng, mắt không nhắm. */
    public static boolean isStillFace(@NonNull FaceFrame f, int faceCount) {
        return f.faceFound && faceCount == 1 && Math.abs(f.yaw) <= LivenessSession.YAW_NEUTRAL
                && (f.leftEyeOpen == FaceFrame.UNKNOWN || f.leftEyeOpen >= LivenessSession.EYE_OPEN)
                && (f.rightEyeOpen == FaceFrame.UNKNOWN || f.rightEyeOpen >= LivenessSession.EYE_OPEN);
    }

    @NonNull
    public Status onFrame(@NonNull FaceFrame frame, int faceCount) {
        if (!lookDone) {
            if (frame.faceFound && Math.abs(frame.yaw) <= LivenessSession.YAW_NEUTRAL) {
                lookDone = true;
            }
            return Status.RUNNING;
        }
        if (challengeIndex < challenges.size()) {
            if (session == null) {
                session = new LivenessSession(challenges.get(challengeIndex));
            }
            session.onFrame(frame);
            session.onTick(frame.timestampMs);
            if (session.getState() == LivenessSession.State.TIMED_OUT) {
                return Status.TIMED_OUT;
            }
            if (session.getState() == LivenessSession.State.PASSED) {
                challengeIndex++;
                session = null;
            }
            return Status.RUNNING;
        }
        if (stillFaceSinceMs < 0) {
            stillFaceSinceMs = frame.timestampMs;
        }
        if (frame.timestampMs - stillFaceSinceMs > STILL_FACE_TIMEOUT_MS) {
            return Status.NO_STILL_FACE;
        }
        return isStillFace(frame, faceCount) ? Status.CAPTURE_NOW : Status.RUNNING;
    }
}
