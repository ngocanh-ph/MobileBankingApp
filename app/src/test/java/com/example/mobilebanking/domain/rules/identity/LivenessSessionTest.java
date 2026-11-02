package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.FaceFrame;
import com.example.mobilebanking.domain.model.identity.LivenessAction;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.example.mobilebanking.domain.rules.identity.LivenessSession.State;

/** Máy trạng thái liveness với chuỗi khung hình giả (30 ms một khung). */
public class LivenessSessionTest {

    private static final long STEP = 33L;

    /** Dựng chuỗi khung hình từ các đoạn (số khung, mắt, cười, yaw). */
    private static final class Seq {
        final List<FaceFrame> frames = new ArrayList<>();
        long t = 1_000L;

        Seq face(int count, float eyes, float smile, float yaw) {
            for (int i = 0; i < count; i++) {
                frames.add(FaceFrame.of(t, eyes, smile, yaw));
                t += STEP;
            }
            return this;
        }

        Seq noFace(int count) {
            for (int i = 0; i < count; i++) {
                frames.add(FaceFrame.noFace(t));
                t += STEP;
            }
            return this;
        }

        Seq pause(long ms) {
            t += ms;
            return this;
        }
    }

    @Test
    public void blink_openClosedOpenPasses() {
        Seq s = new Seq().face(5, 0.95f, 0.1f, 0f).face(3, 0.05f, 0.1f, 0f).face(4, 0.95f, 0.1f, 0f);
        assertEquals(State.PASSED, new LivenessSession(LivenessAction.BLINK).run(s.frames));
    }

    @Test
    public void blink_staticOpenEyesNeverPasses() {
        Seq s = new Seq().face(200, 0.95f, 0.1f, 0f);
        LivenessSession session = new LivenessSession(LivenessAction.BLINK);
        assertEquals(State.RUNNING, session.run(s.frames));
        assertEquals(State.TIMED_OUT, session.onTick(s.t + 20_000L));
    }

    @Test
    public void blink_singleNoisyClosedFrameIsIgnored() {
        Seq s = new Seq().face(5, 0.95f, 0.1f, 0f).face(1, 0.05f, 0.1f, 0f).face(5, 0.95f, 0.1f, 0f);
        assertEquals(State.RUNNING, new LivenessSession(LivenessAction.BLINK).run(s.frames));
    }

    @Test
    public void blink_closedFromTheStartThenOpenDoesNotPass() {
        Seq s = new Seq().face(5, 0.05f, 0.1f, 0f).face(5, 0.95f, 0.1f, 0f);
        assertEquals(State.RUNNING, new LivenessSession(LivenessAction.BLINK).run(s.frames));
    }

    @Test
    public void turnLeft_userTurnsLeftPasses() {
        // Camera trước, ảnh không lật: người dùng quay trái => yaw dương
        Seq s = new Seq().face(4, 0.9f, 0.1f, 2f).face(4, 0.9f, 0.1f, 35f);
        assertEquals(State.PASSED, new LivenessSession(LivenessAction.TURN_LEFT).run(s.frames));
    }

    @Test
    public void turnLeft_userTurnsRightDoesNotPass() {
        Seq s = new Seq().face(4, 0.9f, 0.1f, 2f).face(6, 0.9f, 0.1f, -35f);
        assertEquals(State.RUNNING, new LivenessSession(LivenessAction.TURN_LEFT).run(s.frames));
    }

    @Test
    public void turnRight_userTurnsRightPasses() {
        Seq s = new Seq().face(4, 0.9f, 0.1f, 0f).face(4, 0.9f, 0.1f, -30f);
        assertEquals(State.PASSED, new LivenessSession(LivenessAction.TURN_RIGHT).run(s.frames));
    }

    @Test
    public void turn_alreadyTurnedFromTheStartDoesNotPass() {
        Seq s = new Seq().face(10, 0.9f, 0.1f, -35f);
        assertEquals(State.RUNNING, new LivenessSession(LivenessAction.TURN_RIGHT).run(s.frames));
    }

    @Test
    public void turn_rearCameraKeepsYawSign() {
        LivenessSession session = new LivenessSession(LivenessAction.TURN_RIGHT, 10_000L, false);
        Seq s = new Seq().face(4, 0.9f, 0.1f, 0f).face(4, 0.9f, 0.1f, 30f);
        assertEquals(State.PASSED, session.run(s.frames));
    }

    @Test
    public void smile_neutralThenSmilePasses() {
        Seq s = new Seq().face(4, 0.9f, 0.05f, 0f).face(4, 0.9f, 0.95f, 0f);
        assertEquals(State.PASSED, new LivenessSession(LivenessAction.SMILE).run(s.frames));
    }

    @Test
    public void smile_photoAlreadySmilingNeverPasses() {
        Seq s = new Seq().face(200, 0.9f, 0.95f, 0f);
        assertEquals(State.RUNNING, new LivenessSession(LivenessAction.SMILE).run(s.frames));
    }

    @Test
    public void everyAction_staticPhotoFails() {
        for (LivenessAction action : LivenessAction.values()) {
            Seq s = new Seq().face(200, 0.9f, 0.5f, 3f);
            LivenessSession session = new LivenessSession(action);
            assertEquals(action.name(), State.RUNNING, session.run(s.frames));
            assertEquals(action.name(), State.TIMED_OUT, session.onTick(s.t + 5_000L));
        }
    }

    @Test
    public void timeout_actionTooSlowFails() {
        Seq s = new Seq().face(5, 0.95f, 0.1f, 0f).pause(11_000L).face(3, 0.05f, 0.1f, 0f).face(4, 0.95f, 0.1f, 0f);
        assertEquals(State.TIMED_OUT, new LivenessSession(LivenessAction.BLINK).run(s.frames));
    }

    @Test
    public void losingFaceResetsTheSequence() {
        Seq s = new Seq().face(5, 0.95f, 0.1f, 0f).face(3, 0.05f, 0.1f, 0f).noFace(3).face(4, 0.95f, 0.1f, 0f);
        assertEquals(State.RUNNING, new LivenessSession(LivenessAction.BLINK).run(s.frames));
    }

    @Test
    public void unknownEyeValuesNeverAdvance() {
        List<FaceFrame> frames = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            frames.add(new FaceFrame(1_000L + i * STEP, true, FaceFrame.UNKNOWN, FaceFrame.UNKNOWN,
                    FaceFrame.UNKNOWN, 0f));
        }
        assertEquals(State.RUNNING, new LivenessSession(LivenessAction.BLINK).run(frames));
    }

    @Test
    public void oneEyeUnknownUsesTheOtherEye() {
        List<FaceFrame> frames = new ArrayList<>();
        long t = 1_000L;
        float[] values = {0.9f, 0.9f, 0.1f, 0.1f, 0.9f, 0.9f};
        for (float v : values) {
            frames.add(new FaceFrame(t, true, v, FaceFrame.UNKNOWN, 0f, 0f));
            t += STEP;
        }
        assertEquals(State.PASSED, new LivenessSession(LivenessAction.BLINK).run(frames));
    }

    @Test
    public void duplicatedOrBackwardsTimestampsAreIgnored() {
        LivenessSession session = new LivenessSession(LivenessAction.SMILE);
        session.onFrame(FaceFrame.of(1_000L, 0.9f, 0.05f, 0f));
        session.onFrame(FaceFrame.of(1_000L, 0.9f, 0.05f, 0f));
        session.onFrame(FaceFrame.of(900L, 0.9f, 0.05f, 0f));
        assertEquals(0, session.getStep());
        session.onFrame(FaceFrame.of(1_033L, 0.9f, 0.05f, 0f));
        assertEquals(1, session.getStep());
    }

    @Test
    public void afterPassedLaterFramesDoNotChangeResult() {
        Seq s = new Seq().face(4, 0.9f, 0.05f, 0f).face(4, 0.9f, 0.95f, 0f).pause(60_000L).face(2, 0.9f, 0.0f, 0f);
        assertEquals(State.PASSED, new LivenessSession(LivenessAction.SMILE).run(s.frames));
    }

    @Test
    public void pick_isDeterministicWithSeedAndCoversAllActions() {
        Set<LivenessAction> seen = new HashSet<>();
        Random random = new Random(42);
        for (int i = 0; i < 200; i++) {
            seen.add(LivenessSession.pick(random));
        }
        assertTrue(seen.containsAll(java.util.Arrays.asList(LivenessAction.values())));
        assertEquals(LivenessSession.pick(new Random(7)), LivenessSession.pick(new Random(7)));
    }

    @Test
    public void remainingMs_countsDownFromFirstFrame() {
        LivenessSession session = new LivenessSession(LivenessAction.BLINK, 10_000L, true);
        assertEquals(10_000L, session.remainingMs(5_000L));
        session.onFrame(FaceFrame.of(1_000L, 0.9f, 0f, 0f));
        assertEquals(7_000L, session.remainingMs(4_000L));
        assertEquals(0L, session.remainingMs(99_000L));
    }
}
