package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.KycRecord;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * So khớp một vector vừa quét với hồ sơ đã đăng ký. Thuần Java. Vector khác model hoặc khác số chiều với hồ sơ KHÔNG
 * so được nên không bao giờ được coi là khớp.
 */
public final class FaceMatcher {

    public enum Outcome {
        MATCH,
        MISMATCH,
        /** Chưa có hồ sơ, hoặc hồ sơ chỉ là bản ghi giữ chỗ không có vector. */
        NOT_ENROLLED,
        /** Hồ sơ tạo bằng model khác: phải đăng ký lại. */
        MODEL_CHANGED
    }

    /** Kết quả kèm điểm cosine (NaN khi không so được); điểm chỉ để hiển thị debug, không ghi log. */
    public static final class Result {
        @NonNull
        public final Outcome outcome;
        public final double score;

        Result(@NonNull Outcome outcome, double score) {
            this.outcome = outcome;
            this.score = score;
        }
    }

    private FaceMatcher() {
    }

    @NonNull
    public static Result match(@Nullable KycRecord record, @NonNull float[] probe, @NonNull String modelVersion,
                               double threshold) {
        if (record == null || !record.hasEmbedding()) {
            return new Result(Outcome.NOT_ENROLLED, Double.NaN);
        }
        float[] enrolled = record.getEmbedding();
        if (!record.getModelVersion().equals(modelVersion) || enrolled == null || enrolled.length != probe.length) {
            return new Result(Outcome.MODEL_CHANGED, Double.NaN);
        }
        double score = FaceMath.cosine(enrolled, probe);
        return new Result(score >= threshold ? Outcome.MATCH : Outcome.MISMATCH, score);
    }
}
