package com.example.mobilebanking.domain.rules.banking;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.Policy;

import java.util.EnumSet;
import java.util.Set;

/**
 * Quy tắc bắt buộc xác thực sinh trắc học (QĐ 2345/QĐ-NHNN, Product Definition mục 5). Cần sinh trắc khi:
 * một giao dịch lớn hơn ngưỡng từng lần, hoặc tổng trong ngày (đã dùng + giao dịch này) lớn hơn ngưỡng ngày,
 * hoặc đây là thiết bị mới. Đúng bằng ngưỡng thì chưa cần. Ngưỡng đọc từ {@link Policy}, không hardcode.
 */
public final class BiometricRule {

    /** Lý do cần sinh trắc học, dùng để giải thích cho người dùng ở màn xác nhận. */
    public enum Reason { AMOUNT_OVER_PER_TXN, DAILY_TOTAL_EXCEEDED, NEW_DEVICE }

    private final long perTxnThreshold;
    private final long dailyThreshold;

    public BiometricRule(@NonNull Policy policy) {
        this(policy.getBiometricPerTxn(), policy.getBiometricDaily());
    }

    public BiometricRule(long perTxnThreshold, long dailyThreshold) {
        this.perTxnThreshold = perTxnThreshold;
        this.dailyThreshold = dailyThreshold;
    }

    public boolean requiresBiometric(long amount, long dailyUsed, boolean newDevice) {
        return !reasons(amount, dailyUsed, newDevice).isEmpty();
    }

    /** Mọi lý do đang thỏa; rỗng nghĩa là chỉ cần Smart OTP. */
    @NonNull
    public Set<Reason> reasons(long amount, long dailyUsed, boolean newDevice) {
        Set<Reason> reasons = EnumSet.noneOf(Reason.class);
        if (amount > perTxnThreshold) {
            reasons.add(Reason.AMOUNT_OVER_PER_TXN);
        }
        if (Math.addExact(dailyUsed, amount) > dailyThreshold) {
            reasons.add(Reason.DAILY_TOTAL_EXCEEDED);
        }
        if (newDevice) {
            reasons.add(Reason.NEW_DEVICE);
        }
        return reasons;
    }

    public long getPerTxnThreshold() {
        return perTxnThreshold;
    }

    public long getDailyThreshold() {
        return dailyThreshold;
    }
}
