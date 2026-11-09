package com.example.mobilebanking.domain.usecase.transaction;

import androidx.annotation.NonNull;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.model.transaction.TransferRequest;
import com.example.mobilebanking.domain.model.transaction.TransferResult;
import com.example.mobilebanking.domain.port.TransferFaultInjector;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.rules.AuthDecision;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.rules.FeeCalculator;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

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

        // Xác thực: giao dịch lớn (BiometricRule) cần Smart OTP và khuôn mặt; giao dịch nhỏ cần Smart OTP hoặc chỉ khuôn mặt (FaceID)
        boolean needFace = new BiometricRule(policy)
                .requiresBiometric(request.getAmount(), source.getEffectiveDailyUsed(today), request.isNewDevice());
        AuthDecision auth = AuthDecision.decide(needFace, request.isOtpVerified(), request.isFaceVerified());
        if (!auth.isAuthenticated()) {
            return service.recordFailure(request, fee, auth.getMissing() == AuthDecision.Missing.OTP
                    ? TransferFailure.OTP_REQUIRED : TransferFailure.FACE_REQUIRED);
        }
        return service.transfer(request, fee, auth.getMethod());
    }

    /** Ghi nhận thất bại do bước xác thực (ví dụ sai OTP quá số lần) trước khi chạm đến tiền. */
    @NonNull
    public TransferResult fail(@NonNull TransferRequest request, @NonNull Policy policy, @NonNull TransferFailure failure) {
        long fee = new FeeCalculator(policy.getFeeTable())
                .calculate(request.getRecipient().isInternal(), Math.max(request.getAmount(), 0));
        return service.recordFailure(request, fee, failure);
    }
}
