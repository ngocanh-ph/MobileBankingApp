package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;

/**
 * Kết quả kiểm tra một giao dịch chuyển tiền. {@link Code#OK} khi hợp lệ; ngược lại là mã lỗi rõ ràng
 * kèm một số liệu để hiển thị ({@code limit}: hạn mức/số dư liên quan, tính bằng VND).
 */
public final class ValidationResult {

    public enum Code {
        OK,
        AMOUNT_NOT_POSITIVE,
        ACCOUNT_NOT_ACTIVE,
        INSUFFICIENT_BALANCE,
        EXCEEDS_PER_TXN_LIMIT,
        EXCEEDS_DAILY_LIMIT,
        EXCEEDS_INTERBANK_LIMIT,
        /** Người nhận trùng tài khoản nguồn (chuyển cho chính mình). */
        SAME_ACCOUNT
    }

    private static final ValidationResult VALID = new ValidationResult(Code.OK, 0);

    private final Code code;
    private final long limit;

    private ValidationResult(@NonNull Code code, long limit) {
        this.code = code;
        this.limit = limit;
    }

    @NonNull
    public static ValidationResult ok() {
        return VALID;
    }

    @NonNull
    public static ValidationResult error(@NonNull Code code, long limit) {
        if (code == Code.OK) {
            throw new IllegalArgumentException("OK không phải lỗi");
        }
        return new ValidationResult(code, limit);
    }

    public boolean isValid() {
        return code == Code.OK;
    }

    @NonNull
    public Code getCode() {
        return code;
    }

    /**
     * Số liệu đi kèm lỗi: số dư khả dụng (INSUFFICIENT_BALANCE), hạn mức mỗi giao dịch, hạn mức ngày còn
     * lại hoặc hạn mức liên ngân hàng tương ứng với mã lỗi. 0 khi hợp lệ.
     */
    public long getLimit() {
        return limit;
    }
}
