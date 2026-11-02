package com.example.mobilebanking.domain.model.identity;

/** Thử thách liveness được chọn ngẫu nhiên cho mỗi lần xác thực. */
public enum LivenessAction {
    BLINK,
    TURN_LEFT,
    TURN_RIGHT,
    SMILE
}
