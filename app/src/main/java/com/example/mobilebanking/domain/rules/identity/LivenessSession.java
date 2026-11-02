package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.FaceFrame;
import com.example.mobilebanking.domain.model.identity.LivenessAction;
import androidx.annotation.NonNull;

import java.util.List;
import java.util.Random;

/**
 * Máy trạng thái liveness thuần Java: nhận chuỗi khung hình {@link FaceFrame}, quyết định ĐẠT, HẾT GIỜ hay đang
 * chạy. Mỗi thử thách cần một chuỗi trạng thái, không phải một khung hình, nên ảnh tĩnh không thể đạt:
 * <ul>
 * <li>BLINK: mắt mở, rồi nhắm, rồi mở lại.</li>
 * <li>TURN_LEFT/TURN_RIGHT: nhìn thẳng, rồi quay quá ngưỡng về đúng phía.</li>
 * <li>SMILE: mặt không cười, rồi cười.</li>
 * </ul>
 * Mỗi bước phải giữ ít nhất {@link #REQUIRED_FRAMES} khung hình liên tiếp để một khung nhiễu không đủ qua. Mất mặt
 * khỏi khung hình thì chuỗi làm lại từ đầu. Giới hạn thời gian tính từ khung đầu tiên nhận được.
 */
public final class LivenessSession {

    public enum State {
        RUNNING,
        PASSED,
        TIMED_OUT
    }

    public static final long DEFAULT_TIMEOUT_MS = 10_000L;
    public static final int REQUIRED_FRAMES = 2;
    public static final float EYE_OPEN = 0.7f;
    public static final float EYE_CLOSED = 0.3f;
    public static final float SMILE_ON = 0.8f;
    public static final float SMILE_OFF = 0.3f;
    public static final float YAW_NEUTRAL = 12f;
    public static final float YAW_TURNED = 25f;

    private final LivenessAction action;
    private final long timeoutMs;
    /**
     * Camera trước: ML Kit tính yaw trên ảnh không lật gương, nên yaw dương là người dùng quay sang TRÁI của họ.
     * true thì đảo dấu để "quay trái/phải" đúng theo người dùng. Chưa kiểm trên máy thật (xem báo cáo pha A).
     */
    private final boolean frontCamera;

    private State state = State.RUNNING;
    private long startMs = -1;
    private int step;
    private int streak;
    private long lastTimestamp = Long.MIN_VALUE;

    public LivenessSession(@NonNull LivenessAction action, long timeoutMs, boolean frontCamera) {
        this.action = action;
        this.timeoutMs = timeoutMs;
        this.frontCamera = frontCamera;
    }

    public LivenessSession(@NonNull LivenessAction action) {
        this(action, DEFAULT_TIMEOUT_MS, true);
    }

    /** Chọn ngẫu nhiên một thử thách. */
    @NonNull
    public static LivenessAction pick(@NonNull Random random) {
        LivenessAction[] all = LivenessAction.values();
        return all[random.nextInt(all.length)];
    }

    @NonNull
    public LivenessAction getAction() {
        return action;
    }

    @NonNull
    public State getState() {
        return state;
    }

    /** Số bước đã xong, để UI hiện tiến độ. */
    public int getStep() {
        return step;
    }

    public int getTotalSteps() {
        return action == LivenessAction.BLINK ? 3 : 2;
    }

    public long remainingMs(long nowMs) {
        return startMs < 0 ? timeoutMs : Math.max(0, timeoutMs - (nowMs - startMs));
    }

    /** Đưa một khung hình vào. Sau khi đã ĐẠT hoặc HẾT GIỜ, các khung sau bị bỏ qua. */
    @NonNull
    public State onFrame(@NonNull FaceFrame frame) {
        if (state != State.RUNNING || frame.timestampMs <= lastTimestamp) {
            return state;
        }
        lastTimestamp = frame.timestampMs;
        if (startMs < 0) {
            startMs = frame.timestampMs;
        }
        if (frame.timestampMs - startMs > timeoutMs) {
            state = State.TIMED_OUT;
            return state;
        }
        if (!frame.faceFound) {
            step = 0;
            streak = 0;
            return state;
        }
        if (stepSatisfied(frame)) {
            streak++;
            if (streak >= REQUIRED_FRAMES) {
                step++;
                streak = 0;
                if (step >= getTotalSteps()) {
                    state = State.PASSED;
                }
            }
        } else {
            streak = 0;
        }
        return state;
    }

    /** Hết giờ ngay cả khi camera không gửi khung nào (gọi từ bộ đếm giờ của UI). */
    @NonNull
    public State onTick(long nowMs) {
        if (state == State.RUNNING && startMs >= 0 && nowMs - startMs > timeoutMs) {
            state = State.TIMED_OUT;
        }
        return state;
    }

    /** Chạy cả chuỗi khung hình (cho test), trả trạng thái cuối. */
    @NonNull
    public State run(@NonNull List<FaceFrame> frames) {
        for (FaceFrame frame : frames) {
            onFrame(frame);
        }
        return state;
    }

    private boolean stepSatisfied(FaceFrame f) {
        switch (action) {
            case BLINK:
                float eyes = eyesOpen(f);
                if (eyes == FaceFrame.UNKNOWN) {
                    return false;
                }
                return step == 1 ? eyes <= EYE_CLOSED : eyes >= EYE_OPEN;
            case SMILE:
                if (f.smile == FaceFrame.UNKNOWN) {
                    return false;
                }
                return step == 0 ? f.smile <= SMILE_OFF : f.smile >= SMILE_ON;
            case TURN_LEFT:
            case TURN_RIGHT:
                // userYaw dương khi người dùng quay sang phải của họ
                float userYaw = frontCamera ? -f.yaw : f.yaw;
                if (step == 0) {
                    return Math.abs(userYaw) <= YAW_NEUTRAL;
                }
                return action == LivenessAction.TURN_RIGHT ? userYaw >= YAW_TURNED : userYaw <= -YAW_TURNED;
            default:
                return false;
        }
    }

    /** Trung bình hai mắt; một mắt không tính được thì dùng mắt còn lại; cả hai không có thì UNKNOWN. */
    private static float eyesOpen(FaceFrame f) {
        boolean l = f.leftEyeOpen != FaceFrame.UNKNOWN;
        boolean r = f.rightEyeOpen != FaceFrame.UNKNOWN;
        if (l && r) {
            return (f.leftEyeOpen + f.rightEyeOpen) / 2f;
        }
        return l ? f.leftEyeOpen : r ? f.rightEyeOpen : FaceFrame.UNKNOWN;
    }
}
