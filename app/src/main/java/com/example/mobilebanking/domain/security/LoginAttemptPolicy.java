package com.example.mobilebanking.domain.security;

import androidx.annotation.NonNull;

import java.time.Clock;

/**
 * Đếm lần nhập sai mật khẩu khi đăng nhập, theo từng số điện thoại, ngay trên thiết bị. Đủ {@link #MAX_ATTEMPTS} lần sai
 * thì chặn đăng nhập số đó trên máy này {@link #LOCK_MILLIS}; đăng nhập đúng hoặc hết thời gian chặn thì đếm lại từ đầu.
 *
 * <p>Giới hạn đã chấp nhận (không có máy chủ, chưa đăng nhập thì không ghi được Firestore): xóa dữ liệu ứng dụng hoặc đổi
 * thiết bị sẽ đếm lại. Việc khóa tài khoản trên máy chủ chỉ có cho Smart OTP ({@link LockoutPolicy}).
 */
public final class LoginAttemptPolicy {

    public static final int MAX_ATTEMPTS = 5;
    public static final long LOCK_MILLIS = 15L * 60 * 1000;

    /** Trạng thái đếm của một số điện thoại. */
    public static final class State {
        public final int failed;
        /** Mốc hết chặn (epoch mili giây); 0 khi không bị chặn. */
        public final long lockedUntilMillis;

        public State(int failed, long lockedUntilMillis) {
            this.failed = failed;
            this.lockedUntilMillis = lockedUntilMillis;
        }
    }

    /** Nơi lưu bền (SharedPreferences ở bản app, bộ nhớ ở bản test). */
    public interface Store {
        @NonNull
        State load(@NonNull String key);

        void save(@NonNull String key, @NonNull State state);

        void clear(@NonNull String key);
    }

    private final Store store;
    private final Clock clock;

    public LoginAttemptPolicy(@NonNull Store store, @NonNull Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    /** Số mili giây còn bị chặn, 0 nếu đang được đăng nhập. Hết chặn thì tự đếm lại từ đầu. */
    public long lockedRemainingMillis(@NonNull String key) {
        State state = store.load(key);
        if (state.lockedUntilMillis <= 0) {
            return 0;
        }
        long remaining = state.lockedUntilMillis - clock.millis();
        if (remaining <= 0) {
            store.clear(key);
            return 0;
        }
        return remaining;
    }

    /** Ghi một lần sai; trả số lần còn được thử (0 nghĩa là lần sai này vừa kích hoạt chặn). */
    public int recordFailure(@NonNull String key) {
        State state = store.load(key);
        int failed = state.failed + 1;
        if (failed >= MAX_ATTEMPTS) {
            store.save(key, new State(failed, clock.millis() + LOCK_MILLIS));
            return 0;
        }
        store.save(key, new State(failed, 0));
        return MAX_ATTEMPTS - failed;
    }

    /** Đăng nhập đúng: xóa bộ đếm. */
    public void recordSuccess(@NonNull String key) {
        store.clear(key);
    }
}
