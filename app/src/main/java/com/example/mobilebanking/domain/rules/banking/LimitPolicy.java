package com.example.mobilebanking.domain.rules.banking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.banking.Policy;

/**
 * Hạn mức do khách tự đặt cho từng tài khoản (Product Definition mục 5): phải dương, không thấp hơn mức tối thiểu,
 * không vượt mặc định trong {@link Policy} (500 triệu mỗi giao dịch, 1 tỷ mỗi ngày) và hạn mức mỗi giao dịch không
 * vượt hạn mức ngày. {@link TransferLimitRule} đọc đúng hạn mức này từ tài khoản nên đặt thấp hơn là có hiệu lực ngay.
 */
public final class LimitPolicy {

    /** Hạn mức tối thiểu cho phép đặt (Figma: "Từ 1.000.000 ₫"). */
    public static final long MIN_LIMIT = 1_000_000L;

    public enum Error { NOT_POSITIVE, BELOW_MINIMUM, EXCEEDS_POLICY_PER_TXN, EXCEEDS_POLICY_DAILY, PER_TXN_ABOVE_DAILY }

    private LimitPolicy() {
    }

    /** null nếu hợp lệ; thứ tự kiểm tra cố định nên lỗi trả về luôn xác định. */
    @Nullable
    public static Error validate(long perTxn, long daily, @NonNull Policy policy) {
        if (perTxn <= 0 || daily <= 0) {
            return Error.NOT_POSITIVE;
        }
        if (perTxn < MIN_LIMIT || daily < MIN_LIMIT) {
            return Error.BELOW_MINIMUM;
        }
        if (perTxn > policy.getDefaultPerTxnLimit()) {
            return Error.EXCEEDS_POLICY_PER_TXN;
        }
        if (daily > policy.getDefaultDailyLimit()) {
            return Error.EXCEEDS_POLICY_DAILY;
        }
        if (perTxn > daily) {
            return Error.PER_TXN_ABOVE_DAILY;
        }
        return null;
    }
}
