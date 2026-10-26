package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;

/**
 * Hồ sơ khuôn mặt của khách (kyc/{uid}): vector đặc trưng đã chuẩn hóa L2, ảnh mặt đã căn chỉnh nén JPEG Base64 để
 * cán bộ xem lại, và dấu vết ai đăng ký khi nào. Bất biến. {@code embedding} null nghĩa là bản ghi giữ chỗ do luồng tạo
 * khách cũ ghi (chưa quét mặt thật): coi như CHƯA ĐĂNG KÝ.
 */
public final class KycRecord {

    private final String uid;
    @Nullable
    private final float[] embedding;
    @Nullable
    private final String faceJpegBase64;
    private final String modelVersion;
    private final String enrolledBy;
    private final Instant enrolledAt;

    public KycRecord(@NonNull String uid, @Nullable float[] embedding, @Nullable String faceJpegBase64,
                     @NonNull String modelVersion, @NonNull String enrolledBy, @NonNull Instant enrolledAt) {
        this.uid = uid;
        this.embedding = embedding == null ? null : embedding.clone();
        this.faceJpegBase64 = faceJpegBase64;
        this.modelVersion = modelVersion;
        this.enrolledBy = enrolledBy;
        this.enrolledAt = enrolledAt;
    }

    @NonNull
    public String getUid() {
        return uid;
    }

    /** Bản sao của vector; null khi chưa quét mặt thật. */
    @Nullable
    public float[] getEmbedding() {
        return embedding == null ? null : embedding.clone();
    }

    /** true khi có vector dùng được để so khớp. */
    public boolean hasEmbedding() {
        return embedding != null && embedding.length > 0;
    }

    @Nullable
    public String getFaceJpegBase64() {
        return faceJpegBase64;
    }

    @NonNull
    public String getModelVersion() {
        return modelVersion;
    }

    @NonNull
    public String getEnrolledBy() {
        return enrolledBy;
    }

    @NonNull
    public Instant getEnrolledAt() {
        return enrolledAt;
    }
}
