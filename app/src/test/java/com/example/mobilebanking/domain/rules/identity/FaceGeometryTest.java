package com.example.mobilebanking.domain.rules.identity;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FaceGeometryTest {

    @Test
    public void rollDegrees_levelEyesNeedNoRotation() {
        assertEquals(0.0, FaceGeometry.rollDegrees(100f, 200f, 200f, 200f), 1e-6);
    }

    @Test
    public void rollDegrees_rightEyeLowerRotatesCounterClockwise() {
        // Mắt phải thấp hơn 45 độ (y hướng xuống): xoay ngược chiều kim đồng hồ 45 độ để dựng lại
        assertEquals(-45.0, FaceGeometry.rollDegrees(100f, 100f, 200f, 200f), 1e-6);
    }

    @Test
    public void rollDegrees_samePointIsZero() {
        assertEquals(0.0, FaceGeometry.rollDegrees(10f, 10f, 10f, 10f), 1e-6);
    }

    @Test
    public void cropSquare_centeredOnBoxWithMargin() {
        FaceGeometry.Square s = FaceGeometry.cropSquare(100f, 100f, 200f, 160f, 1.5f);
        assertEquals(150f, s.size, 1e-6);
        assertEquals(150f - 75f, s.left, 1e-6);
        assertEquals(130f - 75f, s.top, 1e-6);
    }
}
