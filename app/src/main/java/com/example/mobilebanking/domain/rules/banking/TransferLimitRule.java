package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.rules.identity.ValidationResult;
import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountStatus;
import com.example.mobilebanking.domain.model.banking.Policy;

import java.time.LocalDate;

/**
 * Kiểm tra một giao dịch chuyển tiền trước khi cho đi tiếp: tài khoản nguồn ACTIVE, số tiền dương,
 * số dư đủ trả cả số tiền và phí, không vượt hạn mức mỗi giao dịch (perTxnLimit), không vượt hạn mức ngày
 * (dailyUsed + số tiền <= dailyLimit, dailyUsed tự về 0 khi sang ngày mới) và, nếu liên ngân hàng,
 * không vượt trần mỗi giao dịch trong Policy. Thuần Java, test được bằng JUnit.
 * Thứ tự kiểm tra cố định nên mã lỗi trả về luôn xác định.
 */
public final class TransferLimitRule {

    private final long interbankMaxPerTxn;

    public TransferLimitRule(@NonNull Policy policy) {
        this(policy.getInterbankMaxPerTxn());
    }

    public TransferLimitRule(long interbankMaxPerTxn) {
        this.interbankMaxPerTxn = interbankMaxPerTxn;
    }

    /**
     * @param source    tài khoản nguồn
     * @param amount    số tiền chuyển (VND)
     * @param fee       phí giao dịch (VND), người gửi chịu thêm ngoài số tiền
     * @param interbank true nếu chuyển sang ngân hàng khác
     * @param today     ngày hiện tại theo giờ Việt Nam, để biết hạn mức ngày đã sang ngày mới chưa
     */
    @NonNull
    public ValidationResult validate(@NonNull Account source, long amount, long fee, boolean interbank,
                                     @NonNull LocalDate today) {
        if (source.getStatus() != AccountStatus.ACTIVE) {
            return ValidationResult.error(ValidationResult.Code.ACCOUNT_NOT_ACTIVE, 0);
        }
        if (amount <= 0) {
            return ValidationResult.error(ValidationResult.Code.AMOUNT_NOT_POSITIVE, 0);
        }
        if (Math.addExact(amount, fee) > source.getBalance()) {
            return ValidationResult.error(ValidationResult.Code.INSUFFICIENT_BALANCE, source.getBalance());
        }
        if (amount > source.getPerTxnLimit()) {
            return ValidationResult.error(ValidationResult.Code.EXCEEDS_PER_TXN_LIMIT, source.getPerTxnLimit());
        }
        long remainingToday = source.getDailyRemaining(today);
        if (amount > remainingToday) {
            return ValidationResult.error(ValidationResult.Code.EXCEEDS_DAILY_LIMIT, remainingToday);
        }
        if (interbank && amount > interbankMaxPerTxn) {
            return ValidationResult.error(ValidationResult.Code.EXCEEDS_INTERBANK_LIMIT, interbankMaxPerTxn);
        }
        return ValidationResult.ok();
    }
}
