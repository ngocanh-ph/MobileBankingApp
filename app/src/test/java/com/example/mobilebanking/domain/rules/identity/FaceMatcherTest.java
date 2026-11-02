package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.KycRecord;
import com.example.mobilebanking.domain.model.identity.LivenessAction;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class FaceMatcherTest {

    private static final String MODEL = "tflite-112-128-nchw-x2";

    private static KycRecord record(float[] embedding, String model) {
        return new KycRecord("u1", embedding, null, model, "off", Instant.parse("2026-10-01T00:00:00Z"));
    }

    @Test
    public void sameVector_matches() {
        float[] v = FaceMath.l2Normalize(new float[]{1f, 2f, 3f, 4f});
        FaceMatcher.Result r = FaceMatcher.match(record(v, MODEL), v, MODEL, 0.5);
        assertEquals(FaceMatcher.Outcome.MATCH, r.outcome);
        assertEquals(1.0, r.score, 1e-6);
    }

    @Test
    public void orthogonalVector_mismatches() {
        float[] a = {1f, 0f, 0f, 0f};
        float[] b = {0f, 1f, 0f, 0f};
        assertEquals(FaceMatcher.Outcome.MISMATCH, FaceMatcher.match(record(a, MODEL), b, MODEL, 0.5).outcome);
    }

    @Test
    public void scoreEqualToThreshold_matches() {
        float[] a = {1f, 0f};
        float[] b = {0.5f, (float) Math.sqrt(0.75)};
        assertEquals(FaceMatcher.Outcome.MATCH, FaceMatcher.match(record(a, MODEL), b, MODEL, 0.5 - 1e-6).outcome);
    }

    @Test
    public void noRecord_orPlaceholderRecord_isNotEnrolled() {
        float[] v = {1f, 0f};
        assertEquals(FaceMatcher.Outcome.NOT_ENROLLED, FaceMatcher.match(null, v, MODEL, 0.5).outcome);
        assertEquals(FaceMatcher.Outcome.NOT_ENROLLED, FaceMatcher.match(record(null, "mock"), v, MODEL, 0.5).outcome);
    }

    @Test
    public void differentModelOrDimension_neverMatches() {
        float[] v = {1f, 0f};
        assertEquals(FaceMatcher.Outcome.MODEL_CHANGED, FaceMatcher.match(record(v, "other"), v, MODEL, 0.5).outcome);
        assertEquals(FaceMatcher.Outcome.MODEL_CHANGED,
                FaceMatcher.match(record(v, MODEL), new float[]{1f, 0f, 0f}, MODEL, 0.5).outcome);
    }

    @Test
    public void livenessPlan_picksTwoDistinctChallenges() {
        Random random = new Random(7);
        for (int i = 0; i < 50; i++) {
            List<LivenessAction> plan = LivenessPlan.pick(random);
            assertEquals(LivenessPlan.CHALLENGE_COUNT, plan.size());
            assertEquals(2, new HashSet<>(plan).size());
        }
    }

    @Test
    public void livenessPlan_coversEveryChallengeOverManyDraws() {
        Random random = new Random(1);
        Set<LivenessAction> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            seen.addAll(new ArrayList<>(LivenessPlan.pick(random)));
        }
        assertTrue(seen.containsAll(java.util.Arrays.asList(LivenessAction.values())));
    }

    @Test
    public void faceAttempts_exhaustAfterThreeFailures_andResetClears() {
        FaceAttempts attempts = new FaceAttempts();
        assertEquals(3, attempts.remaining());
        assertEquals(false, attempts.recordFailure());
        assertEquals(false, attempts.recordFailure());
        assertEquals(1, attempts.remaining());
        assertEquals(true, attempts.recordFailure());
        assertTrue(attempts.isExhausted());
        assertEquals(true, attempts.recordFailure());
        assertEquals(3, attempts.failures());
        attempts.reset();
        assertEquals(3, attempts.remaining());
    }
}
