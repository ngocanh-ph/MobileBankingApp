package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;

import java.util.List;

/** Gộp nhiều vector của cùng một người (cán bộ đăng ký chụp vài khung liên tiếp) thành một vector chuẩn hóa L2. Thuần Java. */
public final class EmbeddingAverager {

    private EmbeddingAverager() {
    }

    /** Trung bình rồi chuẩn hóa; danh sách rỗng hoặc khác số chiều thì ném {@link IllegalArgumentException}. */
    @NonNull
    public static float[] average(@NonNull List<float[]> embeddings) {
        if (embeddings.isEmpty()) {
            throw new IllegalArgumentException("Không có vector nào để gộp");
        }
        int dimension = embeddings.get(0).length;
        float[] sum = new float[dimension];
        for (float[] e : embeddings) {
            if (e.length != dimension) {
                throw new IllegalArgumentException("Các vector khác số chiều");
            }
            for (int i = 0; i < dimension; i++) {
                sum[i] += e[i];
            }
        }
        return FaceMath.l2Normalize(sum);
    }
}
