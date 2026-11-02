package com.example.mobilebanking.domain.model.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;

/**
 * Hồ sơ eKYC của khách (kyc/{uid}): vector đặc trưng khuôn mặt đã chuẩn hóa L2, ảnh mặt đã căn chỉnh nén JPEG Base64 để
 * cán bộ xem lại, ảnh hai mặt CCCD (JPEG Base64, chỉ lưu, không OCR) và dấu vết ai đăng ký khi nào. Bất biến.
 * {@code embedding} null nghĩa là bản ghi giữ chỗ do luồng tạo khách cũ ghi (chưa quét mặt thật): coi như CHƯA ĐĂNG KÝ.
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
    @Nullable
    private final String idFrontBase64;
    @Nullable
    private final String idBackBase64;

    public KycRecord(@NonNull String uid, @Nullable float[] embedding, @Nullable String faceJpegBase64,
                     @NonNull String modelVersion, @NonNull String enrolledBy, @NonNull Instant enrolledAt) {
        this(uid, embedding, faceJpegBase64, modelVersion, enrolledBy, enrolledAt, null, null);
    }

    public KycRecord(@NonNull String uid, @Nullable float[] embedding, @Nullable String faceJpegBase64,
                     @NonNull String modelVersion, @NonNull String enrolledBy, @NonNull Instant enrolledAt,
                     @Nullable String idFrontBase64, @Nullable String idBackBase64) {
        this.uid = uid;
        this.embedding = embedding == null ? null : embedding.clone();
        this.faceJpegBase64 = faceJpegBase64;
        this.modelVersion = modelVersion;
        this.enrolledBy = enrolledBy;
        this.enrolledAt = enrolledAt;
        this.idFrontBase64 = idFrontBase64;
        this.idBackBase64 = idBackBase64;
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

    /** Ảnh mặt trước CCCD (JPEG Base64); null khi chưa chụp (khách tạo trước khi có tính năng này). */
    @Nullable
    public String getIdFrontBase64() {
        return idFrontBase64;
    }

    /** Ảnh mặt sau CCCD (JPEG Base64); null khi chưa chụp. */
    @Nullable
    public String getIdBackBase64() {
        return idBackBase64;
    }

    public boolean hasIdPhotos() {
        return idFrontBase64 != null && idBackBase64 != null;
    }
}
