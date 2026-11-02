package com.example.mobilebanking.domain.rules.identity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FaceMathTest {

    private static final double EPS = 1e-6;

    @Test
    public void l2Normalize_returnsUnitVector() {
        float[] out = FaceMath.l2Normalize(new float[]{3f, 4f});
        assertEquals(0.6, out[0], EPS);
        assertEquals(0.8, out[1], EPS);
        assertEquals(1.0, FaceMath.norm(out), EPS);
    }

    @Test(expected = IllegalArgumentException.class)
    public void l2Normalize_zeroVectorRejected() {
        FaceMath.l2Normalize(new float[]{0f, 0f, 0f});
    }

    @Test(expected = IllegalArgumentException.class)
    public void l2Normalize_nanRejected() {
        FaceMath.l2Normalize(new float[]{1f, Float.NaN});
    }

    @Test
    public void cosine_identicalOppositeOrthogonal() {
        float[] a = {1f, 2f, 3f};
        assertEquals(1.0, FaceMath.cosine(a, a), EPS);
        assertEquals(-1.0, FaceMath.cosine(a, new float[]{-1f, -2f, -3f}), EPS);
        assertEquals(0.0, FaceMath.cosine(new float[]{1f, 0f}, new float[]{0f, 1f}), EPS);
    }

    @Test
    public void cosine_ignoresScale() {
        assertEquals(1.0, FaceMath.cosine(new float[]{1f, 1f}, new float[]{5f, 5f}), EPS);
    }

    @Test(expected = IllegalArgumentException.class)
    public void cosine_differentDimensionRejected() {
        FaceMath.cosine(new float[]{1f, 2f}, new float[]{1f, 2f, 3f});
    }

    @Test(expected = IllegalArgumentException.class)
    public void cosine_zeroVectorRejected() {
        FaceMath.cosine(new float[]{0f, 0f}, new float[]{1f, 2f});
    }

    @Test
    public void isMatch_thresholdIsInclusive() {
        assertTrue(FaceMath.isMatch(0.5, 0.5));
        assertTrue(FaceMath.isMatch(0.8, 0.5));
        assertFalse(FaceMath.isMatch(0.49, 0.5));
    }

    @Test
    public void sanitizeThreshold_invalidFallsBackToDefault() {
        assertEquals(0.62, FaceMath.sanitizeThreshold(0.62), EPS);
        assertEquals(FaceMath.DEFAULT_MATCH_THRESHOLD, FaceMath.sanitizeThreshold(0), EPS);
        assertEquals(FaceMath.DEFAULT_MATCH_THRESHOLD, FaceMath.sanitizeThreshold(-0.3), EPS);
        assertEquals(FaceMath.DEFAULT_MATCH_THRESHOLD, FaceMath.sanitizeThreshold(1.5), EPS);
        assertEquals(FaceMath.DEFAULT_MATCH_THRESHOLD, FaceMath.sanitizeThreshold(Double.NaN), EPS);
    }
}
