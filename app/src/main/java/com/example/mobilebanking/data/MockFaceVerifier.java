package com.example.mobilebanking.data;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.security.FaceVerifier;
import com.example.mobilebanking.domain.security.LivenessChallenge;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Mock xác thực khuôn mặt: giả lập liveness thành công (không dùng camera, ML Kit hay TFLite). Bản thật làm ở khối
 * eKYC; xem docs/BACKLOG.md.
 */
public class MockFaceVerifier implements FaceVerifier {

    private static final List<LivenessChallenge> CHALLENGES = Collections.unmodifiableList(Arrays.asList(
            LivenessChallenge.LOOK_STRAIGHT, LivenessChallenge.BLINK, LivenessChallenge.TURN_LEFT));

    @NonNull
    @Override
    public List<LivenessChallenge> challenges() {
        return CHALLENGES;
    }

    @Override
    public boolean verify(@NonNull String userId) {
        return true;
    }
}
