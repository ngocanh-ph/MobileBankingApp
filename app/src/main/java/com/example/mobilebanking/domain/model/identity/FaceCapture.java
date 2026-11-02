package com.example.mobilebanking.domain.model.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Kết quả một lần quét mặt để đăng ký (tạo khách mới hoặc đăng ký lại): vector đã gộp và chuẩn hóa, ảnh mặt nén JPEG
 * Base64 (có thể vắng) và phiên bản model sinh vector. Chỉ sống trong bộ nhớ cho tới khi ghi vào kyc/{uid}.
 */
public final class FaceCapture {

    private final float[] embedding;
    @Nullable
    private final String faceJpegBase64;
    private final String modelVersion;

    public FaceCapture(@NonNull float[] embedding, @Nullable String faceJpegBase64, @NonNull String modelVersion) {
        this.embedding = embedding.clone();
        this.faceJpegBase64 = faceJpegBase64;
        this.modelVersion = modelVersion;
    }

    @NonNull
    public float[] getEmbedding() {
        return embedding.clone();
    }

    @Nullable
    public String getFaceJpegBase64() {
        return faceJpegBase64;
    }

    @NonNull
    public String getModelVersion() {
        return modelVersion;
    }
}
