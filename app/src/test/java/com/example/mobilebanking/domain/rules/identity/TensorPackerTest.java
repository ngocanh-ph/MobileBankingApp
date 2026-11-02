package com.example.mobilebanking.domain.rules.identity;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TensorPackerTest {

    // ARGB_8888 của Android: 0xAARRGGBB. Hai điểm: đỏ thuần và một điểm (R=10, G=20, B=30); size 2 nên 4 điểm
    private static final int RED = 0xFFFF0000;
    private static final int RGB_10_20_30 = 0xFF0A141E;
    private static final int[] PIXELS = {RED, RGB_10_20_30, 0xFF000000, 0xFFFFFFFF};

    @Test
    public void nchw_putsRedPlaneThenGreenThenBlue() {
        float[] out = TensorPacker.pack(PIXELS, 2, true, ImageNormalization.SCALE_255);
        assertEquals(12, out.length);
        assertArrayEquals(new float[]{1f, 10 / 255f, 0f, 1f}, slice(out, 0), 1e-6f);
        assertArrayEquals(new float[]{0f, 20 / 255f, 0f, 1f}, slice(out, 4), 1e-6f);
        assertArrayEquals(new float[]{0f, 30 / 255f, 0f, 1f}, slice(out, 8), 1e-6f);
    }

    @Test
    public void nhwc_interleavesRgbPerPixel() {
        float[] out = TensorPacker.pack(PIXELS, 2, false, ImageNormalization.SCALE_255);
        assertArrayEquals(new float[]{1f, 0f, 0f}, slice(out, 0, 3), 1e-6f);
        assertArrayEquals(new float[]{10 / 255f, 20 / 255f, 30 / 255f}, slice(out, 3, 3), 1e-6f);
    }

    @Test
    public void alphaIsIgnored() {
        float[] opaque = TensorPacker.pack(new int[]{0xFF0A141E}, 1, true, ImageNormalization.SCALE_255);
        float[] clear = TensorPacker.pack(new int[]{0x000A141E}, 1, true, ImageNormalization.SCALE_255);
        assertArrayEquals(opaque, clear, 0f);
    }

    @Test
    public void normalizations_matchFormulas() {
        assertEquals(0f, ImageNormalization.SCALE_255.apply(0), 0f);
        assertEquals(1f, ImageNormalization.SCALE_255.apply(255), 1e-6f);
        assertEquals(0f, ImageNormalization.MEAN_127_STD_128.apply(0) + 127.5f / 128f, 1e-6f);
        assertEquals((255 - 127.5f) / 128f, ImageNormalization.MEAN_127_STD_128.apply(255), 1e-6f);
        assertEquals(1f, ImageNormalization.MEAN_127_STD_127.apply(255), 1e-6f);
        assertEquals(-1f, ImageNormalization.MEAN_127_STD_127.apply(0), 1e-6f);
    }

    @Test
    public void normalizationCyclesThroughAllKinds() {
        ImageNormalization n = ImageNormalization.SCALE_255;
        n = n.next();
        assertEquals(ImageNormalization.MEAN_127_STD_128, n);
        n = n.next();
        assertEquals(ImageNormalization.MEAN_127_STD_127, n);
        assertEquals(ImageNormalization.SCALE_255, n.next());
    }

    @Test(expected = IllegalArgumentException.class)
    public void wrongPixelCount_isRejected() {
        TensorPacker.pack(new int[3], 2, true, ImageNormalization.SCALE_255);
    }

    private static float[] slice(float[] a, int from) {
        return slice(a, from, 4);
    }

    private static float[] slice(float[] a, int from, int length) {
        float[] out = new float[length];
        System.arraycopy(a, from, out, 0, length);
        return out;
    }
}
