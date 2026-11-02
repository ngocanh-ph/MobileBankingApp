package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Duration;
import java.time.Instant;

/**
 * Chống brute force PIN/OTP (T6): đếm lần sai LIÊN TIẾP kể từ lần đúng gần nhất. Cứ mỗi {@code maxAttempts} lần sai thì
 * khóa tạm {@code lockMinutes} phút (trong lúc khóa mọi lần thử bị từ chối và không được đếm thêm). Sau
 * {@value #LOCKS_BEFORE_ACCOUNT_LOCK} lần khóa tạm mà vẫn chưa đúng lần nào (đủ
 * {@code maxAttempts x LOCKS_BEFORE_ACCOUNT_LOCK} lần sai) thì khóa tài khoản, chỉ cán bộ mở được. Lần đúng đưa mọi thứ
 * về 0. Trạng thái chỉ gồm hai con số ({@code failedAuthCount}, {@code lockedUntil}) khớp users/{uid} nên đồng bộ lên
 * Firestore dễ. Thuần Java, đồng hồ truyền vào.
 */
public final class LockoutPolicy {

    public static final int LOCKS_BEFORE_ACCOUNT_LOCK = 3;

    /** Trạng thái bất biến: số lần sai liên tiếp và thời điểm hết khóa tạm (null nếu không đang khóa). */
    public static final class State {
        private final int failedCount;
        private final Instant lockedUntil;

        public State(int failedCount, @Nullable Instant lockedUntil) {
            this.failedCount = Math.max(0, failedCount);
            this.lockedUntil = lockedUntil;
        }

        @NonNull
        public static State none() {
            return new State(0, null);
        }

        public int getFailedCount() {
            return failedCount;
        }

        @Nullable
        public Instant getLockedUntil() {
            return lockedUntil;
        }

        /** Hợp hai trạng thái (máy này và Firestore): lấy số lần sai lớn hơn và thời điểm hết khóa muộn hơn. */
        @NonNull
        public State mergedWith(@Nullable State other) {
            if (other == null) {
                return this;
            }
            Instant until = lockedUntil == null ? other.lockedUntil
                    : other.lockedUntil == null || lockedUntil.isAfter(other.lockedUntil) ? lockedUntil
                    : other.lockedUntil;
            return new State(Math.max(failedCount, other.failedCount), until);
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof State)) {
                return false;
            }
            State other = (State) o;
            return failedCount == other.failedCount
                    && (lockedUntil == null ? other.lockedUntil == null : lockedUntil.equals(other.lockedUntil));
        }

        @Override
        public int hashCode() {
            return 31 * failedCount + (lockedUntil == null ? 0 : lockedUntil.hashCode());
        }
    }

    /** Kết quả một lần sai: trạng thái mới và có vừa bị khóa tạm hoặc khóa tài khoản không. */
    public static final class Failure {
        private final State state;
        private final boolean counted;
        private final boolean temporarilyLocked;
        private final boolean accountLocked;

        Failure(@NonNull State state, boolean counted, boolean temporarilyLocked, boolean accountLocked) {
            this.state = state;
            this.counted = counted;
            this.temporarilyLocked = temporarilyLocked;
            this.accountLocked = accountLocked;
        }

        @NonNull
        public State getState() {
            return state;
        }

        /** false nếu lần sai bị bỏ qua vì đang trong thời gian khóa. */
        public boolean isCounted() {
            return counted;
        }

        /** Lần sai này vừa kích hoạt khóa tạm. */
        public boolean isTemporarilyLocked() {
            return temporarilyLocked;
        }

        /** Lần sai này đạt ngưỡng khóa tài khoản. */
        public boolean isAccountLocked() {
            return accountLocked;
        }
    }

    public static final int DEFAULT_MAX_ATTEMPTS = 5;
    public static final int DEFAULT_LOCK_MINUTES = 15;
    /** Ngưỡng cấu hình quá lớn coi như hỏng (khóa tài khoản nằm ở maxAttempts x 3 lần sai). */
    public static final int MAX_SANE_ATTEMPTS = 10;
    public static final int MAX_SANE_LOCK_MINUTES = 24 * 60;

    public static final String SOURCE_POLICY = "policy/main";
    public static final String SOURCE_DEFAULT = "mặc định";

    private final int maxAttempts;
    private final Duration lockDuration;
    private final int lockMinutes;
    private final String source;

    public LockoutPolicy(int maxAttempts, int lockMinutes) {
        this(maxAttempts, lockMinutes, SOURCE_POLICY);
    }

    public LockoutPolicy(int maxAttempts, int lockMinutes, @NonNull String source) {
        if (maxAttempts < 1 || lockMinutes < 1) {
            throw new IllegalArgumentException("maxAttempts và lockMinutes phải dương");
        }
        this.maxAttempts = maxAttempts;
        this.lockMinutes = lockMinutes;
        this.lockDuration = Duration.ofMinutes(lockMinutes);
        this.source = source;
    }

    /**
     * Ngưỡng từ policy/main: chỉ nhận khi trong khoảng hợp lý (1..{@value #MAX_SANE_ATTEMPTS} lần,
     * 1..{@value #MAX_SANE_LOCK_MINUTES} phút). Giá trị 0, âm hoặc quá lớn (seed sai, đọc lỗi) thì dùng mặc định 5 lần /
     * 15 phút, không bao giờ ném lỗi và không bao giờ biến thành "không khóa".
     */
    @NonNull
    public static LockoutPolicy fromPolicyValues(int otpMaxAttempts, int lockMinutes) {
        boolean attemptsOk = otpMaxAttempts >= 1 && otpMaxAttempts <= MAX_SANE_ATTEMPTS;
        boolean minutesOk = lockMinutes >= 1 && lockMinutes <= MAX_SANE_LOCK_MINUTES;
        if (attemptsOk && minutesOk) {
            return new LockoutPolicy(otpMaxAttempts, lockMinutes, SOURCE_POLICY);
        }
        return new LockoutPolicy(attemptsOk ? otpMaxAttempts : DEFAULT_MAX_ATTEMPTS,
                minutesOk ? lockMinutes : DEFAULT_LOCK_MINUTES,
                SOURCE_DEFAULT + " (policy trả otpMaxAttempts=" + otpMaxAttempts + ", lockMinutes=" + lockMinutes
                        + " không hợp lệ)");
    }

    @NonNull
    public static LockoutPolicy defaults() {
        return new LockoutPolicy(DEFAULT_MAX_ATTEMPTS, DEFAULT_LOCK_MINUTES, SOURCE_DEFAULT);
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public int getLockMinutes() {
        return lockMinutes;
    }

    /** Nguồn ngưỡng (policy/main hay mặc định) để ghi log. */
    @NonNull
    public String getSource() {
        return source;
    }

    /** Đang trong thời gian khóa tạm tại {@code now}. */
    public boolean isLocked(@NonNull State state, @NonNull Instant now) {
        return state.getLockedUntil() != null && now.isBefore(state.getLockedUntil());
    }

    /** Thời gian khóa còn lại, {@link Duration#ZERO} nếu không đang khóa. */
    @NonNull
    public Duration remaining(@NonNull State state, @NonNull Instant now) {
        return isLocked(state, now) ? Duration.between(now, state.getLockedUntil()) : Duration.ZERO;
    }

    /** Số lần sai nữa thì bị khóa tạm. */
    public int attemptsLeft(@NonNull State state) {
        return maxAttempts - (state.getFailedCount() % maxAttempts);
    }

    /** Đã đủ số lần sai để khóa tài khoản. */
    public boolean reachesAccountLock(@NonNull State state) {
        return state.getFailedCount() >= maxAttempts * LOCKS_BEFORE_ACCOUNT_LOCK;
    }

    /** Ghi một lần sai. Đang khóa thì bỏ qua (không đếm). */
    @NonNull
    public Failure onFailure(@NonNull State state, @NonNull Instant now) {
        if (isLocked(state, now)) {
            return new Failure(state, false, false, false);
        }
        int count = state.getFailedCount() + 1;
        boolean lock = count % maxAttempts == 0;
        State next = new State(count, lock ? now.plus(lockDuration) : null);
        return new Failure(next, true, lock, reachesAccountLock(next));
    }

    /** Lần đúng: xóa mọi dấu vết sai. */
    @NonNull
    public State onSuccess() {
        return State.none();
    }
}
