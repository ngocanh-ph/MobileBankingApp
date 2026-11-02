package com.example.mobilebanking.face.domain;

/** Thử thách liveness được chọn ngẫu nhiên cho mỗi lần xác thực. */
public enum LivenessAction {
    BLINK,
    TURN_LEFT,
    TURN_RIGHT,
    SMILE
}
