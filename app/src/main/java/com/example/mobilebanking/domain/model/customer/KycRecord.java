package com.example.mobilebanking.domain.model.customer;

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
    /** Cán bộ đã mở quyền để khách tự quét khuôn mặt trên điện thoại của mình (đóng lại ngay sau khi khách đăng ký). */
    private final boolean enrollmentOpen;

    public KycRecord(@NonNull String uid, @Nullable float[] embedding, @Nullable String faceJpegBase64,
                     @NonNull String modelVersion, @NonNull String enrolledBy, @NonNull Instant enrolledAt) {
        this(uid, embedding, faceJpegBase64, modelVersion, enrolledBy, enrolledAt, null, null);
    }

    public KycRecord(@NonNull String uid, @Nullable float[] embedding, @Nullable String faceJpegBase64,
                     @NonNull String modelVersion, @NonNull String enrolledBy, @NonNull Instant enrolledAt,
                     @Nullable String idFrontBase64, @Nullable String idBackBase64) {
        this(uid, embedding, faceJpegBase64, modelVersion, enrolledBy, enrolledAt, idFrontBase64, idBackBase64, false);
    }

    public KycRecord(@NonNull String uid, @Nullable float[] embedding, @Nullable String faceJpegBase64,
                     @NonNull String modelVersion, @NonNull String enrolledBy, @NonNull Instant enrolledAt,
                     @Nullable String idFrontBase64, @Nullable String idBackBase64, boolean enrollmentOpen) {
        this.enrollmentOpen = enrollmentOpen;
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

    /** true khi cán bộ đang mở quyền đăng ký khuôn mặt cho khách này. */
    public boolean isEnrollmentOpen() {
        return enrollmentOpen;
    }

    /** Bản sao với cờ quyền đăng ký đổi; mọi dữ liệu khác giữ nguyên. */
    @NonNull
    public KycRecord withEnrollmentOpen(boolean open) {
        return new KycRecord(uid, embedding, faceJpegBase64, modelVersion, enrolledBy, enrolledAt, idFrontBase64,
                idBackBase64, open);
    }

    /**
     * Bản ghi sau khi khách tự quét: thay vector, ảnh mặt và người đăng ký bằng chính khách, đóng quyền đăng ký;
     * ảnh CCCD do cán bộ chụp giữ nguyên.
     */
    @NonNull
    public KycRecord withSelfEnrolledFace(@NonNull float[] newEmbedding, @Nullable String newFaceJpegBase64,
                                          @NonNull String newModelVersion, @NonNull Instant at) {
        return new KycRecord(uid, newEmbedding, newFaceJpegBase64, newModelVersion, uid, at, idFrontBase64,
                idBackBase64, false);
    }

    /**
     * Bản ghi sau khi cán bộ quét khuôn mặt hộ khách tại quầy (khách đồng ý): thay vector và người đăng ký bằng cán bộ,
     * đóng quyền đăng ký; ảnh CCCD giữ nguyên. Không lưu ảnh mặt (cán bộ không xem lại khuôn mặt khách).
     */
    @NonNull
    public KycRecord withCounterEnrolledFace(@NonNull float[] newEmbedding, @NonNull String newModelVersion,
                                             @NonNull String officerUid, @NonNull Instant at) {
        return new KycRecord(uid, newEmbedding, null, newModelVersion, officerUid, at, idFrontBase64, idBackBase64,
                false);
    }
}
