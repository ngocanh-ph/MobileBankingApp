package com.example.mobilebanking.domain.model.identity;

import androidx.annotation.NonNull;

import java.time.Duration;

/** Kết quả kiểm Smart OTP: đúng, sai (còn mấy lần), đang khóa tạm (còn bao lâu), khóa tài khoản, hoặc chưa kích hoạt. */
public final class OtpCheck {

    public enum Status { OK, WRONG, LOCKED, ACCOUNT_LOCKED, NOT_ACTIVE }

    private static final OtpCheck OK = new OtpCheck(Status.OK, 0, Duration.ZERO);
    private static final OtpCheck ACCOUNT_LOCKED = new OtpCheck(Status.ACCOUNT_LOCKED, 0, Duration.ZERO);
    private static final OtpCheck NOT_ACTIVE = new OtpCheck(Status.NOT_ACTIVE, 0, Duration.ZERO);

    private final Status status;
    private final int attemptsLeft;
    private final Duration lockedFor;
    private final boolean triggered;

    private OtpCheck(Status status, int attemptsLeft, Duration lockedFor) {
        this(status, attemptsLeft, lockedFor, false);
    }

    private OtpCheck(Status status, int attemptsLeft, Duration lockedFor, boolean triggered) {
        this.status = status;
        this.attemptsLeft = attemptsLeft;
        this.lockedFor = lockedFor;
        this.triggered = triggered;
    }

    @NonNull
    public static OtpCheck ok() {
        return OK;
    }

    @NonNull
    public static OtpCheck wrong(int attemptsLeft) {
        return new OtpCheck(Status.WRONG, attemptsLeft, Duration.ZERO);
    }

    @NonNull
    public static OtpCheck locked(@NonNull Duration lockedFor) {
        return new OtpCheck(Status.LOCKED, 0, lockedFor);
    }

    /** Lần sai VỪA RỒI chạm ngưỡng và kích hoạt khóa tạm (khác với việc đang khóa từ trước). */
    @NonNull
    public static OtpCheck lockedNow(@NonNull Duration lockedFor) {
        return new OtpCheck(Status.LOCKED, 0, lockedFor, true);
    }

    /** Lần sai vừa rồi chạm ngưỡng khóa tài khoản. */
    @NonNull
    public static OtpCheck accountLockedNow() {
        return new OtpCheck(Status.ACCOUNT_LOCKED, 0, Duration.ZERO, true);
    }

    @NonNull
    public static OtpCheck accountLocked() {
        return ACCOUNT_LOCKED;
    }

    @NonNull
    public static OtpCheck notActive() {
        return NOT_ACTIVE;
    }

    @NonNull
    public Status getStatus() {
        return status;
    }

    public boolean isOk() {
        return status == Status.OK;
    }

    /** Số lần sai nữa thì bị khóa tạm (chỉ có nghĩa khi {@link Status#WRONG}). */
    public int getAttemptsLeft() {
        return attemptsLeft;
    }

    /** Thời gian khóa tạm còn lại (chỉ có nghĩa khi {@link Status#LOCKED}). */
    @NonNull
    public Duration getLockedFor() {
        return lockedFor;
    }

    /** true nếu chính lần nhập này vừa kích hoạt khóa (hết ngưỡng): luồng giao dịch phải hủy giao dịch. */
    public boolean isTriggered() {
        return triggered;
    }

    /** Bị chặn hẳn (khóa tạm, khóa tài khoản hoặc chưa kích hoạt): không tính là một lần sai của luồng giao dịch. */
    public boolean isBlocked() {
        return status == Status.LOCKED || status == Status.ACCOUNT_LOCKED || status == Status.NOT_ACTIVE;
    }
}
