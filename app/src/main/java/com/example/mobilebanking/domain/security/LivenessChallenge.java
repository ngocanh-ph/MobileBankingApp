package com.example.mobilebanking.domain.security;

/** Các thử thách liveness hiển thị khi xác thực khuôn mặt (thật sự đo bằng ML Kit ở khối eKYC). */
public enum LivenessChallenge {
    LOOK_STRAIGHT,
    BLINK,
    TURN_LEFT
}
