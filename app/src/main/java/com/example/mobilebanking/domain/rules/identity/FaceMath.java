package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;

/**
 * Phần toán thuần Java của so khớp khuôn mặt: chuẩn hóa L2, cosine similarity và so với ngưỡng. Không phụ thuộc
 * Android để test bằng JUnit.
 */
public final class FaceMath {

    /**
     * Ngưỡng cosine mặc định khi policy/main chưa có faceMatchThreshold. TẠM THỜI: đây là giá trị tham khảo cho họ
     * MobileFaceNet (cùng người thường trên 0,6; khác người dưới 0,4), phải chỉnh theo số đo thật ở eKYC Lab.
     */
    public static final double DEFAULT_MATCH_THRESHOLD = 0.5;

    private FaceMath() {
    }

    /** Độ dài (chuẩn L2) của vector. */
    public static double norm(@NonNull float[] v) {
        double sum = 0;
        for (float x : v) {
            sum += (double) x * x;
        }
        return Math.sqrt(sum);
    }

    /**
     * Trả vector mới có độ dài 1. Vector toàn 0 hoặc chứa NaN/vô cực không chuẩn hóa được: ném
     * {@link IllegalArgumentException} (model lỗi hoặc khung hình hỏng, không được coi là "khớp").
     */
    @NonNull
    public static float[] l2Normalize(@NonNull float[] v) {
        double n = norm(v);
        if (v.length == 0 || n == 0 || Double.isNaN(n) || Double.isInfinite(n)) {
            throw new IllegalArgumentException("Vector không chuẩn hóa được");
        }
        float[] out = new float[v.length];
        for (int i = 0; i < v.length; i++) {
            out[i] = (float) (v[i] / n);
        }
        return out;
    }

    /** Cosine similarity trong [-1, 1]. Hai vector phải cùng số chiều và khác 0. */
    public static double cosine(@NonNull float[] a, @NonNull float[] b) {
        if (a.length != b.length || a.length == 0) {
            throw new IllegalArgumentException("Hai vector khác số chiều: " + a.length + " và " + b.length);
        }
        double dot = 0;
        double na = 0;
        double nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            na += (double) a[i] * a[i];
            nb += (double) b[i] * b[i];
        }
        double denom = Math.sqrt(na) * Math.sqrt(nb);
        if (denom == 0 || Double.isNaN(denom)) {
            throw new IllegalArgumentException("Vector có độ dài 0 hoặc NaN");
        }
        return Math.max(-1.0, Math.min(1.0, dot / denom));
    }

    /** Khớp khi cosine lớn hơn hoặc bằng ngưỡng. */
    public static boolean isMatch(double cosine, double threshold) {
        return cosine >= threshold;
    }

    /** Ngưỡng hợp lệ nằm trong (0, 1]; ngoài khoảng (policy sai) thì dùng mặc định thay vì chấp nhận mọi khuôn mặt. */
    public static double sanitizeThreshold(double threshold) {
        if (Double.isNaN(threshold) || threshold <= 0 || threshold > 1) {
            return DEFAULT_MATCH_THRESHOLD;
        }
        return threshold;
    }
}
