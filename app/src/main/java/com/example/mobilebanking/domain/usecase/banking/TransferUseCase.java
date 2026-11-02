package com.example.mobilebanking.domain.usecase.banking;

import com.example.mobilebanking.domain.model.banking.TransferFailure;
import com.example.mobilebanking.domain.model.banking.TransferRequest;
import com.example.mobilebanking.domain.model.banking.TransferResult;
import com.example.mobilebanking.domain.repository.banking.TransferFaultInjector;
import com.example.mobilebanking.domain.repository.banking.TransferLedger;
import com.example.mobilebanking.domain.rules.banking.BiometricRule;
import com.example.mobilebanking.domain.rules.banking.FeeCalculator;
import com.example.mobilebanking.domain.rules.banking.TransferLimitRule;
import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.identity.AuthMethod;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.rules.identity.ValidationResult;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Luồng chuyển tiền chuẩn (Architecture mục 4): kiểm tra idempotency theo txnId, tính phí, validate bằng
 * TransferLimitRule, kiểm tra đã đủ xác thực chưa theo BiometricRule (Smart OTP luôn cần; khuôn mặt khi rule yêu cầu),
 * rồi giao cho TransactionService thực hiện nguyên tử. Mọi thất bại đều có mã tham chiếu và lý do rõ ràng.
 */
public final class TransferUseCase {

    private final TransferLedger ledger;
    private final TransactionService service;
    private final Clock clock;
    private final TransferFaultInjector faults;

    public TransferUseCase(@NonNull TransferLedger ledger, @NonNull TransactionService service, @NonNull Clock clock,
                           @NonNull TransferFaultInjector faults) {
        this.ledger = ledger;
        this.service = service;
        this.clock = clock;
        this.faults = faults;
    }

    @NonNull
    public TransferResult execute(@NonNull TransferRequest request, @NonNull Policy policy) {
        TransferResult existing = ledger.findResult(request.getTxnId());
        if (existing != null) {
            return existing;
        }
        boolean internal = request.getRecipient().isInternal();
        long fee = new FeeCalculator(policy.getFeeTable()).calculate(internal, Math.max(request.getAmount(), 0));

        if (faults.shouldFailTransfer()) {
            return service.recordFailure(request, fee, TransferFailure.SYSTEM_ERROR);
        }
        Account source = ledger.findAccount(request.getFromAccountNumber());
        if (source == null || !source.getOwnerUid().equals(request.getSenderUid())) {
            return service.recordFailure(request, fee, TransferFailure.ACCOUNT_NOT_FOUND);
        }
        if (internal && request.getRecipient().getAccountNumber().equals(source.getNumber())) {
            return service.recordFailure(request, fee, TransferFailure.SAME_ACCOUNT);
        }
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        ValidationResult validation = new TransferLimitRule(policy)
                .validate(source, request.getAmount(), fee, !internal, today);
        if (!validation.isValid()) {
            return service.recordFailure(request, fee, TransferFailure.fromValidation(validation.getCode()));
        }

        // Xác thực: Smart OTP luôn cần; khuôn mặt khi BiometricRule yêu cầu
        if (!request.isOtpVerified()) {
            return service.recordFailure(request, fee, TransferFailure.OTP_REQUIRED);
        }
        boolean needFace = new BiometricRule(policy)
                .requiresBiometric(request.getAmount(), source.getEffectiveDailyUsed(today), request.isNewDevice());
        if (needFace && !request.isFaceVerified()) {
            return service.recordFailure(request, fee, TransferFailure.FACE_REQUIRED);
        }
        AuthMethod method = needFace || request.isFaceVerified() ? AuthMethod.OTP_FACE : AuthMethod.OTP;
        return service.transfer(request, fee, method);
    }

    /** Ghi nhận thất bại do bước xác thực (ví dụ sai OTP quá số lần) trước khi chạm đến tiền. */
    @NonNull
    public TransferResult fail(@NonNull TransferRequest request, @NonNull Policy policy, @NonNull TransferFailure failure) {
        long fee = new FeeCalculator(policy.getFeeTable())
                .calculate(request.getRecipient().isInternal(), Math.max(request.getAmount(), 0));
        return service.recordFailure(request, fee, failure);
    }
}
