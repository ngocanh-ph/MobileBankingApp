package com.example.mobilebanking.domain.security;

import androidx.annotation.NonNull;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Mã SMS giả lập cho bước đổi mật khẩu lần đầu của khách do cán bộ tạo (thay cho vân tay ở thiết bị mới, vì không có
 * dịch vụ SMS miễn phí). Mã 6 số ngẫu nhiên, hết hạn sau {@link #VALIDITY_SECONDS} giây, nhập sai {@link #MAX_ATTEMPTS}
 * lần thì khóa cho tới khi phát mã mới. Mã được tạo và hiển thị trên chính máy nên KHÔNG chứng minh được số điện thoại
 * thuộc về người dùng; đây là giới hạn của bản demo, ghi rõ trong báo cáo.
 */
public final class SimulatedSms {

    /** Kết quả kiểm tra mã. */
    public enum Result {
        /** Đúng: mã bị tiêu thụ, không dùng lại được. */
        OK,
        /** Sai, còn lượt thử. */
        WRONG,
        /** Hết hạn: cần phát mã mới. */
        EXPIRED,
        /** Nhập sai quá số lần: cần phát mã mới. */
        LOCKED,
        /** Chưa phát mã nào cho khách này. */
        NO_CODE
    }

    public static final int MAX_ATTEMPTS = 3;
    public static final long VALIDITY_SECONDS = 300;

    private static final class Pending {
        final String code;
        final Instant expiresAt;
        int wrongAttempts;

        Pending(String code, Instant expiresAt) {
            this.code = code;
            this.expiresAt = expiresAt;
        }
    }

    private final Clock clock;
    private final SecureRandom random;
    private final Map<String, Pending> pending = new HashMap<>();

    public SimulatedSms(@NonNull Clock clock, @NonNull SecureRandom random) {
        this.clock = clock;
        this.random = random;
    }

    /** Phát mã mới cho khách (thay mã cũ nếu còn). Trả về mã để hiển thị như tin nhắn SMS. */
    @NonNull
    public synchronized String issue(@NonNull String userId) {
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        pending.put(userId, new Pending(code, clock.instant().plusSeconds(VALIDITY_SECONDS)));
        return code;
    }

    /** Kiểm tra mã khách nhập. So sánh theo thời gian cố định để không lộ mã qua thời gian phản hồi. */
    @NonNull
    public synchronized Result verify(@NonNull String userId, @NonNull String input) {
        Pending entry = pending.get(userId);
        if (entry == null) {
            return Result.NO_CODE;
        }
        if (!clock.instant().isBefore(entry.expiresAt)) {
            pending.remove(userId);
            return Result.EXPIRED;
        }
        if (entry.wrongAttempts >= MAX_ATTEMPTS) {
            return Result.LOCKED;
        }
        boolean match = MessageDigest.isEqual(entry.code.getBytes(StandardCharsets.UTF_8),
                input.getBytes(StandardCharsets.UTF_8));
        if (match) {
            pending.remove(userId);
            return Result.OK;
        }
        entry.wrongAttempts++;
        return entry.wrongAttempts >= MAX_ATTEMPTS ? Result.LOCKED : Result.WRONG;
    }

    /** Số lượt nhập còn lại của mã hiện tại (0 nếu không có mã). */
    public synchronized int remainingAttempts(@NonNull String userId) {
        Pending entry = pending.get(userId);
        return entry == null ? 0 : Math.max(0, MAX_ATTEMPTS - entry.wrongAttempts);
    }
}
