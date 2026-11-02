package com.example.mobilebanking.domain.model.identity;

/**
 * Chỉ số của một khung hình camera sau khi ML Kit phân tích. Không chứa ảnh. Xác suất nằm trong [0, 1]; một chỉ số
 * không tính được (ML Kit trả -1) thì để {@link #UNKNOWN}.
 */
public final class FaceFrame {

    public static final float UNKNOWN = -1f;

    public final long timestampMs;
    public final boolean faceFound;
    public final float leftEyeOpen;
    public final float rightEyeOpen;
    public final float smile;
    /** headEulerAngleY của ML Kit: dương khi mặt quay về bên phải của ảnh. */
    public final float yaw;

    public FaceFrame(long timestampMs, boolean faceFound, float leftEyeOpen, float rightEyeOpen, float smile,
                     float yaw) {
        this.timestampMs = timestampMs;
        this.faceFound = faceFound;
        this.leftEyeOpen = leftEyeOpen;
        this.rightEyeOpen = rightEyeOpen;
        this.smile = smile;
        this.yaw = yaw;
    }

    public static FaceFrame noFace(long timestampMs) {
        return new FaceFrame(timestampMs, false, UNKNOWN, UNKNOWN, UNKNOWN, 0f);
    }

    public static FaceFrame of(long timestampMs, float eyesOpen, float smile, float yaw) {
        return new FaceFrame(timestampMs, true, eyesOpen, eyesOpen, smile, yaw);
    }
}
