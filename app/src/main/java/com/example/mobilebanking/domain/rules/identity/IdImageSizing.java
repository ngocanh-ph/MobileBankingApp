package com.example.mobilebanking.domain.rules.identity;

/**
 * Cỡ ảnh CCCD sau khi nén để lưu Firestore (dưới 1 MiB mỗi document, còn chỗ cho vector và ảnh mặt): thu nhỏ sao cho cạnh
 * dài không vượt {@link #MAX_EDGE}, giữ tỷ lệ, không phóng to ảnh nhỏ. Thuần Java để test bằng JUnit.
 */
public final class IdImageSizing {

    /** Cạnh dài tối đa (px): đủ đọc rõ chữ trên CCCD khi cán bộ xem lại, ảnh JPEG chừng 100 đến 150 KB. */
    public static final int MAX_EDGE = 1000;
    public static final int JPEG_QUALITY = 70;

    private IdImageSizing() {
    }

    /** Kích thước đích {width, height}, mỗi chiều tối thiểu 1. */
    public static int[] fit(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Kích thước ảnh không hợp lệ: " + width + "x" + height);
        }
        int longest = Math.max(width, height);
        if (longest <= MAX_EDGE) {
            return new int[]{width, height};
        }
        double scale = (double) MAX_EDGE / longest;
        return new int[]{Math.max(1, (int) Math.round(width * scale)), Math.max(1, (int) Math.round(height * scale))};
    }
}
