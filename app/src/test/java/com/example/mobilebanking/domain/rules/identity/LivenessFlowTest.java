package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.FaceFrame;
import com.example.mobilebanking.domain.model.identity.LivenessAction;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class LivenessFlowTest {

    private static final float OPEN = 0.9f;
    private static final float CLOSED = 0.1f;

    private long t;

    private FaceFrame frame(float eyes, float smile, float yaw) {
        t += 100;
        return FaceFrame.of(t, eyes, smile, yaw);
    }

    private LivenessFlow flow() {
        return new LivenessFlow(Arrays.asList(LivenessAction.BLINK, LivenessAction.SMILE));
    }

    /** Đẩy các khung giống nhau đủ để một bước qua (mỗi bước cần 2 khung liên tiếp). */
    private LivenessFlow.Status feed(LivenessFlow flow, FaceFrame template, int count) {
        LivenessFlow.Status last = LivenessFlow.Status.RUNNING;
        for (int i = 0; i < count; i++) {
            last = flow.onFrame(frame(template.leftEyeOpen, template.smile, template.yaw), 1);
        }
        return last;
    }

    @Test
    public void fullHappyPath_reachesCaptureAfterBothChallenges() {
        LivenessFlow flow = flow();
        assertEquals(0, flow.rowsDone());
        feed(flow, FaceFrame.of(0, OPEN, 0f, 0f), 1);
        assertEquals(1, flow.rowsDone());
        // Chớp mắt: mở, nhắm, mở
        feed(flow, FaceFrame.of(0, OPEN, 0f, 0f), 2);
        feed(flow, FaceFrame.of(0, CLOSED, 0f, 0f), 2);
        feed(flow, FaceFrame.of(0, OPEN, 0f, 0f), 2);
        assertEquals(2, flow.rowsDone());
        // Cười: không cười rồi cười
        feed(flow, FaceFrame.of(0, OPEN, 0.1f, 0f), 2);
        assertFalse(flow.isWaitingForStillFace());
        feed(flow, FaceFrame.of(0, OPEN, 0.95f, 0f), 2);
        assertEquals(3, flow.rowsDone());
        assertTrue(flow.isWaitingForStillFace());
        // Khung thẳng mặt, mắt mở thì chụp
        assertEquals(LivenessFlow.Status.CAPTURE_NOW, flow.onFrame(frame(OPEN, 0.1f, 2f), 1));
    }

    @Test
    public void afterLiveness_turnedOrClosedOrCrowdedFrameIsNotCaptured() {
        LivenessFlow flow = new LivenessFlow(Collections.singletonList(LivenessAction.SMILE));
        feed(flow, FaceFrame.of(0, OPEN, 0f, 0f), 1);
        feed(flow, FaceFrame.of(0, OPEN, 0.1f, 0f), 2);
        feed(flow, FaceFrame.of(0, OPEN, 0.95f, 0f), 2);
        assertTrue(flow.isWaitingForStillFace());
        assertEquals(LivenessFlow.Status.RUNNING, flow.onFrame(frame(OPEN, 0.1f, 30f), 1));
        assertEquals(LivenessFlow.Status.RUNNING, flow.onFrame(frame(CLOSED, 0.1f, 0f), 1));
        assertEquals(LivenessFlow.Status.RUNNING, flow.onFrame(frame(OPEN, 0.1f, 0f), 2));
        assertEquals(LivenessFlow.Status.CAPTURE_NOW, flow.onFrame(frame(OPEN, 0.1f, 0f), 1));
    }

    @Test
    public void challengeTimeout_isReported() {
        LivenessFlow flow = new LivenessFlow(Collections.singletonList(LivenessAction.SMILE));
        feed(flow, FaceFrame.of(0, OPEN, 0f, 0f), 1);
        // Không bao giờ cười: quá 10 giây thì hết giờ
        LivenessFlow.Status status = LivenessFlow.Status.RUNNING;
        for (int i = 0; i < 120 && status == LivenessFlow.Status.RUNNING; i++) {
            status = flow.onFrame(frame(OPEN, 0.1f, 0f), 1);
        }
        assertEquals(LivenessFlow.Status.TIMED_OUT, status);
    }

    @Test
    public void stillFaceNeverArrives_timesOut() {
        LivenessFlow flow = new LivenessFlow(Collections.singletonList(LivenessAction.SMILE));
        feed(flow, FaceFrame.of(0, OPEN, 0f, 0f), 1);
        feed(flow, FaceFrame.of(0, OPEN, 0.1f, 0f), 2);
        feed(flow, FaceFrame.of(0, OPEN, 0.95f, 0f), 2);
        LivenessFlow.Status status = LivenessFlow.Status.RUNNING;
        for (int i = 0; i < 100 && status == LivenessFlow.Status.RUNNING; i++) {
            status = flow.onFrame(frame(OPEN, 0.1f, 40f), 1);
        }
        assertEquals(LivenessFlow.Status.NO_STILL_FACE, status);
    }

    @Test
    public void averager_normalizesAndRejectsBadInput() {
        float[] avg = EmbeddingAverager.average(Arrays.asList(new float[]{1f, 0f}, new float[]{0f, 1f}));
        assertEquals(1.0, FaceMath.norm(avg), 1e-6);
        assertEquals(avg[0], avg[1], 1e-6);
        try {
            EmbeddingAverager.average(Collections.<float[]>emptyList());
            org.junit.Assert.fail();
        } catch (IllegalArgumentException expected) {
            // đúng
        }
        try {
            EmbeddingAverager.average(Arrays.asList(new float[]{1f}, new float[]{1f, 2f}));
            org.junit.Assert.fail();
        } catch (IllegalArgumentException expected) {
            // đúng
        }
    }
}
