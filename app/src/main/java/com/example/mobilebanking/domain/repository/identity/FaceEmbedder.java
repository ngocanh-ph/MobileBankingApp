package com.example.mobilebanking.domain.repository.identity;

import com.example.mobilebanking.domain.rules.identity.ImageNormalization;
import android.graphics.Bitmap;

import androidx.annotation.NonNull;

/**
 * Sinh vector đặc trưng (đã chuẩn hóa L2) từ ảnh mặt đã cắt và căn chỉnh. Bản thật dùng TensorFlow Lite chạy trên
 * máy; ảnh không rời khỏi thiết bị.
 */
public interface FaceEmbedder {

    /** false khi chưa có file model trong assets hoặc không nạp được; lúc đó {@link #embed} không dùng được. */
    boolean isAvailable();

    /** Tên và phiên bản model, lưu cùng vector để biết vector nào so với vector nào. */
    @NonNull
    String modelVersion();

    /** Số chiều của vector. */
    int dimension();

    /** Cạnh ảnh đầu vào (pixel); ảnh truyền vào phải đã được thu về cỡ này. */
    int inputSize();

    @NonNull
    float[] embed(@NonNull Bitmap alignedFace);

    /** Cách chuẩn hóa điểm ảnh đang dùng; bản mock không dùng nên trả mặc định. */
    @NonNull
    default ImageNormalization getNormalization() {
        return ImageNormalization.SCALE_255;
    }

    /** Đổi cách chuẩn hóa (eKYC Lab so bằng số đo); vector đã tính trước đó không còn so được với vector mới. */
    default void setNormalization(@NonNull ImageNormalization normalization) {
    }
}
