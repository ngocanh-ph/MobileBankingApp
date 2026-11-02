package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;

/**
 * Cách chuẩn hóa một kênh màu (0..255) trước khi đưa vào model nhận diện mặt. Model Qualcomm MobileFaceNet khai báo
 * khoảng [0, 1] nên mặc định là {@link #SCALE_255}; hai kiểu còn lại để so bằng số đo ở eKYC Lab. Thuần Java.
 */
public enum ImageNormalization {
    /** pixel / 255, ra [0, 1]. */
    SCALE_255("255", 0f, 255f),
    /** (pixel - 127,5) / 128, ra gần [-1, 1] (kiểu MobileFaceNet gốc). */
    MEAN_127_STD_128("128", 127.5f, 128f),
    /** (pixel - 127,5) / 127,5, ra đúng [-1, 1]. */
    MEAN_127_STD_127("127", 127.5f, 127.5f);

    private final String tag;
    private final float mean;
    private final float std;

    ImageNormalization(String tag, float mean, float std) {
        this.tag = tag;
        this.mean = mean;
        this.std = std;
    }

    public float apply(int channel) {
        return (channel - mean) / std;
    }

    /** Nhãn ngắn ghi vào bảng và CSV của Lab. */
    @NonNull
    public String tag() {
        return tag;
    }

    /** Kiểu kế tiếp, vòng lại từ đầu (nút đổi chuẩn hóa ở Lab). */
    @NonNull
    public ImageNormalization next() {
        ImageNormalization[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
