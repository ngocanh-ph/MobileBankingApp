package com.example.mobilebanking.domain.rules.identity;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class IdImageSizingTest {

    @Test
    public void largePhotoIsScaledDownKeepingRatio() {
        assertArrayEquals(new int[]{1000, 750}, IdImageSizing.fit(4000, 3000));
        assertArrayEquals(new int[]{750, 1000}, IdImageSizing.fit(3000, 4000));
        int[] idCard = IdImageSizing.fit(3264, 2056);
        assertTrue(idCard[0] == IdImageSizing.MAX_EDGE);
        assertTrue(Math.abs((double) idCard[0] / idCard[1] - 3264.0 / 2056) < 0.01);
    }

    @Test
    public void smallPhotoIsNeverEnlarged() {
        assertArrayEquals(new int[]{640, 480}, IdImageSizing.fit(640, 480));
        assertArrayEquals(new int[]{1000, 1000}, IdImageSizing.fit(1000, 1000));
    }

    @Test
    public void extremeRatioKeepsAtLeastOnePixel() {
        int[] size = IdImageSizing.fit(20000, 3);
        assertTrue(size[1] >= 1);
        assertTrue(size[0] == IdImageSizing.MAX_EDGE);
    }

    @Test(expected = IllegalArgumentException.class)
    public void emptyImageIsRejected() {
        IdImageSizing.fit(0, 100);
    }
}
