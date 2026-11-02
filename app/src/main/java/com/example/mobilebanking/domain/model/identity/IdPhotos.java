package com.example.mobilebanking.domain.model.identity;

import androidx.annotation.NonNull;

/**
 * Ảnh hai mặt CCCD cán bộ chụp khi tạo khách, đã nén JPEG và mã hóa Base64. Chỉ lưu để cán bộ xem lại hồ sơ (không OCR,
 * không so khuôn mặt với ảnh trên CCCD). Sống trong bộ nhớ cho tới khi ghi vào kyc/{uid}; không bao giờ vào log hay audit.
 */
public final class IdPhotos {

    /** Giới hạn mỗi ảnh (ký tự Base64), khớp Security Rules `validKyc`. */
    public static final int MAX_BASE64_LENGTH = 350_000;

    private final String frontBase64;
    private final String backBase64;

    public IdPhotos(@NonNull String frontBase64, @NonNull String backBase64) {
        this.frontBase64 = frontBase64;
        this.backBase64 = backBase64;
    }

    @NonNull
    public String getFrontBase64() {
        return frontBase64;
    }

    @NonNull
    public String getBackBase64() {
        return backBase64;
    }
}
