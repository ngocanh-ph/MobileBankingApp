package com.example.mobilebanking.domain.face;

import androidx.annotation.NonNull;

/** Một cặp ảnh đã đo ở eKYC Lab: điểm cosine, thời gian, nhãn do người đo chọn và ngưỡng lúc đo. */
public final class LabMeasurement {

    /** Nhãn thật do người đo chọn bằng nút: hai ảnh là cùng một người hay hai người khác nhau. */
    public enum Label { SAME, DIFFERENT }

    public final double score;
    public final long detectMs;
    public final long embedMs;
    public final Label label;
    public final double threshold;
    /** Nhãn chuẩn hóa ảnh lúc đo ({@link ImageNormalization#tag()}), để so các kiểu chuẩn hóa bằng số đo. */
    @NonNull
    public final String normalization;
    @NonNull
    public final String note;

    public LabMeasurement(double score, long detectMs, long embedMs, @NonNull Label label, double threshold,
                          @NonNull String normalization, @NonNull String note) {
        this.normalization = normalization;
        this.score = score;
        this.detectMs = detectMs;
        this.embedMs = embedMs;
        this.label = label;
        this.threshold = threshold;
        this.note = note;
    }

    /** App có coi cặp này là khớp không, theo ngưỡng lúc đo. */
    public boolean isMatch() {
        return FaceMath.isMatch(score, threshold);
    }
}
