package com.example.mobilebanking.domain.rules.identity;

/**
 * Hình học căn chỉnh mặt, thuần Java: góc xoay để hai mắt nằm ngang và ô vuông cắt quanh mặt. Dùng toạ độ ảnh
 * (gốc ở góc trên trái, y hướng xuống).
 */
public final class FaceGeometry {

    /** Ô vuông cắt (toạ độ ảnh). */
    public static final class Square {
        public final float left;
        public final float top;
        public final float size;

        public Square(float left, float top, float size) {
            this.left = left;
            this.top = top;
            this.size = size;
        }
    }

    private FaceGeometry() {
    }

    /**
     * Góc (độ) cần xoay ảnh theo chiều kim đồng hồ để đường nối hai mắt nằm ngang. Hai mắt theo vị trí trong ảnh:
     * mắt bên trái ảnh là (lx, ly), mắt bên phải ảnh là (rx, ry).
     */
    public static double rollDegrees(float lx, float ly, float rx, float ry) {
        double dx = rx - lx;
        double dy = ry - ly;
        if (dx == 0 && dy == 0) {
            return 0;
        }
        return -Math.toDegrees(Math.atan2(dy, dx));
    }

    /**
     * Ô vuông cắt có tâm ở tâm hộp mặt, cạnh bằng cạnh dài của hộp nhân {@code margin} (vd 1,25 để lấy cả trán và cằm).
     */
    public static Square cropSquare(float boxLeft, float boxTop, float boxRight, float boxBottom, float margin) {
        float cx = (boxLeft + boxRight) / 2f;
        float cy = (boxTop + boxBottom) / 2f;
        float size = Math.max(boxRight - boxLeft, boxBottom - boxTop) * margin;
        return new Square(cx - size / 2f, cy - size / 2f, size);
    }
}
