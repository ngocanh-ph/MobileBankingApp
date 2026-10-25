package com.example.mobilebanking.domain.rules;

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

    private final int maxAttempts;
    private final Duration lockDuration;

    public LockoutPolicy(int maxAttempts, int lockMinutes) {
        if (maxAttempts < 1 || lockMinutes < 1) {
            throw new IllegalArgumentException("maxAttempts và lockMinutes phải dương");
        }
        this.maxAttempts = maxAttempts;
        this.lockDuration = Duration.ofMinutes(lockMinutes);
    }

    public int getMaxAttempts() {
        return maxAttempts;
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
