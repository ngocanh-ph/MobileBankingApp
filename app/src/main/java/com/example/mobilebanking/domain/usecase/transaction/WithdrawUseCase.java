package com.example.mobilebanking.domain.usecase.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.PaymentCommand;
import com.example.mobilebanking.domain.model.transaction.PaymentResult;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.rules.AuthDecision;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Khách tự rút tiền mặt (mô phỏng ATM hoặc quầy), cùng khung bảo mật với chuyển tiền (Architecture mục 4): kiểm tra
 * idempotency theo txnId, tài khoản (của khách, chỉ thanh toán), số dư và hạn mức bằng {@link TransferLimitRule},
 * Smart OTP luôn cần, quét mặt khi {@link BiometricRule} yêu cầu (trên ngưỡng mỗi giao dịch, vượt tổng ngày, thiết bị
 * mới). Qua hết thì giao cho {@link TransactionService#withdrawAsCustomer}. Mọi thất bại có tài khoản hợp lệ đều để lại
 * giao dịch FAILED kèm lý do; tiền chỉ bị trừ khi thành công.
 */
public final class WithdrawUseCase {

    public static final String DEFAULT_DESCRIPTION = "Rút tiền mặt";
    public static final int NOTE_MAX_LENGTH = 120;

    /** Một lần rút: {@code txnId} là idempotency key; {@code otpVerified}, {@code faceVerified} do màn xác thực báo. */
    public static final class Request {
        private final String txnId;
        private final String uid;
        private final String accountNumber;
        private final long amount;
        private final String note;
        private final boolean otpVerified;
        private final boolean faceVerified;
        private final boolean newDevice;

        public Request(@NonNull String txnId, @NonNull String uid, @NonNull String accountNumber, long amount,
                       @Nullable String note, boolean otpVerified, boolean faceVerified, boolean newDevice) {
            this.txnId = txnId;
            this.uid = uid;
            this.accountNumber = accountNumber;
            this.amount = amount;
            this.note = note == null ? "" : note.trim();
            this.otpVerified = otpVerified;
            this.faceVerified = faceVerified;
            this.newDevice = newDevice;
        }

        @NonNull
        public String getTxnId() {
            return txnId;
        }

        public long getAmount() {
            return amount;
        }

        /** Nội dung giao dịch: "Rút tiền mặt", kèm ghi chú của khách nếu có. */
        @NonNull
        String description() {
            String clean = note.length() > NOTE_MAX_LENGTH ? note.substring(0, NOTE_MAX_LENGTH) : note;
            return clean.isEmpty() ? DEFAULT_DESCRIPTION : DEFAULT_DESCRIPTION + " · " + clean;
        }

        @NonNull
        PaymentCommand command(@NonNull AuthMethod method) {
            return new PaymentCommand(txnId, uid, accountNumber, amount, 0, Transaction.Type.WITHDRAW, description(),
                    null, method);
        }
    }

    private final TransferLedger ledger;
    private final TransactionService service;
    private final Clock clock;

    public WithdrawUseCase(@NonNull TransferLedger ledger, @NonNull TransactionService service, @NonNull Clock clock) {
        this.ledger = ledger;
        this.service = service;
        this.clock = clock;
    }

    @NonNull
    public PaymentResult<Void> execute(@NonNull Request request, @NonNull Policy policy) {
        try {
            return doExecute(request, policy);
        } catch (LedgerUnavailableException e) {
            return PaymentResult.<Void>failed(TransferFailure.UNAVAILABLE, null);
        }
    }

    private PaymentResult<Void> doExecute(Request request, Policy policy) {
        Transaction existing = ledger.findTransaction(request.txnId + "-out");
        if (existing != null) {
            return PaymentResult.<Void>replay(existing);
        }
        AuthMethod pending = AuthDecision.forRecording(false, request.otpVerified, request.faceVerified);
        Account source = ledger.findAccount(request.accountNumber);
        if (source == null || !source.getOwnerUid().equals(request.uid)) {
            return service.<Void>recordPaymentFailure(request.command(pending), TransferFailure.ACCOUNT_NOT_FOUND);
        }
        if (source.getType() != AccountType.CHECKING) {
            return service.<Void>recordPaymentFailure(request.command(pending),
                    TransferFailure.ACCOUNT_NOT_WITHDRAWABLE);
        }
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        ValidationResult validation = new TransferLimitRule(policy).validate(source, request.amount, 0, false, today);
        if (!validation.isValid()) {
            return service.<Void>recordPaymentFailure(request.command(pending),
                    TransferFailure.fromValidation(validation.getCode()));
        }
        boolean needFace = new BiometricRule(policy)
                .requiresBiometric(request.amount, source.getEffectiveDailyUsed(today), request.newDevice);
        AuthDecision auth = AuthDecision.decide(needFace, request.otpVerified, request.faceVerified);
        if (!auth.isAuthenticated()) {
            return service.<Void>recordPaymentFailure(request.command(pending), auth.getMissing()
                    == AuthDecision.Missing.OTP ? TransferFailure.OTP_REQUIRED : TransferFailure.FACE_REQUIRED);
        }
        return service.withdrawAsCustomer(request.command(auth.getMethod()));
    }

    /** Ghi nhận thất bại do bước xác thực (sai OTP quá số lần, hết lượt quét mặt) trước khi chạm đến tiền. */
    @NonNull
    public PaymentResult<Void> fail(@NonNull Request request, @NonNull TransferFailure failure) {
        return service.<Void>recordPaymentFailure(request.command(AuthMethod.OTP), failure);
    }
}
