package com.example.mobilebanking.domain.usecase.account;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.account.SavingTerms;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.PaymentCommand;
import com.example.mobilebanking.domain.model.transaction.PaymentResult;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.rules.AccountNumberGenerator;
import com.example.mobilebanking.domain.rules.AuthDecision;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.rules.SavingInterestRule;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Random;
import java.util.Set;

/**
 * Khách tự mở sổ tiết kiệm có kỳ hạn từ tài khoản thanh toán của mình (online). Đi qua ĐÚNG pipeline chuẩn
 * {@link TransactionService#pay} (type SAVING_OPEN): kiểm tra số dư và hạn mức, Smart OTP và khuôn mặt theo
 * {@link BiometricRule}, idempotency theo txnId. Trong cùng khối nguyên tử, tài khoản thanh toán bị trừ đúng số gốc và
 * sổ mới được tạo với gốc bằng số đó (không tạo sổ rỗng rồi nạp sau). Lãi suất lấy từ {@link InterestRateRepository}
 * và chốt tại ngày gửi; tiền gốc cộng lãi khi đáo hạn trả về chính tài khoản nguồn (payoutAccount). Cán bộ vẫn mở sổ
 * ở quầy bằng {@link OpenAccountUseCase}.
 */
public final class OpenSavingUseCase {

    /** Phí mở sổ online: miễn phí. */
    public static final long OPEN_FEE = 0;

    private static final int NUMBER_RETRIES = 5;

    /** Yêu cầu mở sổ; {@code otpVerified}/{@code faceVerified} là các bước xác thực đã làm. */
    public static final class Request {
        private final String txnId;
        private final String ownerUid;
        private final String sourceNumber;
        private final long amount;
        private final int termMonths;
        private final boolean otpVerified;
        private final boolean faceVerified;
        private final boolean newDevice;

        public Request(@NonNull String txnId, @NonNull String ownerUid, @NonNull String sourceNumber, long amount,
                       int termMonths, boolean otpVerified, boolean faceVerified, boolean newDevice) {
            this.txnId = txnId;
            this.ownerUid = ownerUid;
            this.sourceNumber = sourceNumber;
            this.amount = amount;
            this.termMonths = termMonths;
            this.otpVerified = otpVerified;
            this.faceVerified = faceVerified;
            this.newDevice = newDevice;
        }
    }

    /** Kết quả: thành công kèm giao dịch và số sổ vừa mở, hoặc thất bại kèm lý do. */
    public static final class Outcome {
        private final Transaction transaction;
        private final String savingNumber;
        private final TransferFailure failure;

        private Outcome(@Nullable Transaction transaction, @Nullable String savingNumber,
                        @Nullable TransferFailure failure) {
            this.transaction = transaction;
            this.savingNumber = savingNumber;
            this.failure = failure;
        }

        public boolean isSuccess() {
            return failure == null;
        }

        @Nullable
        public Transaction getTransaction() {
            return transaction;
        }

        @Nullable
        public String getSavingNumber() {
            return savingNumber;
        }

        @Nullable
        public TransferFailure getFailure() {
            return failure;
        }
    }

    private final TransferLedger ledger;
    private final InterestRateRepository rates;
    private final TransactionService service;
    private final Clock clock;
    private final Random random;

    public OpenSavingUseCase(@NonNull TransferLedger ledger, @NonNull InterestRateRepository rates,
                             @NonNull TransactionService service, @NonNull Clock clock, @NonNull Random random) {
        this.ledger = ledger;
        this.rates = rates;
        this.service = service;
        this.clock = clock;
        this.random = random;
    }

    /** Tên sổ theo kỳ hạn, giống sổ cán bộ mở ở quầy. */
    @NonNull
    public static String nameFor(int termMonths) {
        return "Tiết kiệm " + termMonths + " tháng";
    }

    /** Các kỳ hạn khách được chọn khi mở sổ (bỏ "không kỳ hạn"). */
    @NonNull
    public java.util.List<InterestRate> selectableRates() {
        java.util.List<InterestRate> result = new java.util.ArrayList<>();
        for (InterestRate rate : rates.getRates()) {
            if (rate.getTermMonths() > 0) {
                result.add(rate);
            }
        }
        return result;
    }

    /** Phương thức xác thực cần cho lần mở sổ này (theo số tiền, hạn mức ngày đã dùng và thiết bị). */
    @NonNull
    public Set<BiometricRule.Reason> authReasons(@NonNull Account source, long amount, @NonNull Policy policy,
                                                 boolean newDevice) {
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        return new BiometricRule(policy).reasons(amount, source.getEffectiveDailyUsed(today), newDevice);
    }

    @NonNull
    public Outcome execute(@NonNull Request request, @NonNull Policy policy) {
        try {
            return doExecute(request, policy);
        } catch (LedgerUnavailableException e) {
            return new Outcome(null, null, TransferFailure.UNAVAILABLE);
        }
    }

    private Outcome doExecute(Request request, Policy policy) {
        return ledger.atomically(() -> {
            Transaction prior = ledger.findTransaction(request.txnId + "-out");
            if (prior != null) {
                return replay(prior);
            }
            Account source = ledger.findAccount(request.sourceNumber);
            if (source == null || source.getType() != AccountType.CHECKING
                    || !source.getOwnerUid().equals(request.ownerUid)) {
                return new Outcome(null, null, TransferFailure.ACCOUNT_NOT_FOUND);
            }
            if (request.amount < SavingInterestRule.MIN_DEPOSIT) {
                return new Outcome(null, null, TransferFailure.AMOUNT_INVALID);
            }
            InterestRate rate = request.termMonths > 0 ? rates.find(request.termMonths) : null;
            if (rate == null) {
                return new Outcome(null, null, TransferFailure.ITEM_NOT_FOUND);
            }
            Instant now = clock.instant();
            LocalDate today = DateUtils.toLocalDate(now);
            boolean needFace = new BiometricRule(policy)
                    .requiresBiometric(request.amount, source.getEffectiveDailyUsed(today), request.newDevice);
            AuthDecision auth = AuthDecision.decide(needFace, request.otpVerified, request.faceVerified);
            AuthMethod method = AuthDecision.forRecording(needFace, request.otpVerified, request.faceVerified);
            PaymentCommand command = command(request, method);
            if (!auth.isAuthenticated()) {
                return fromFailure(service.<String>recordPaymentFailure(command,
                        auth.getMissing() == AuthDecision.Missing.OTP
                                ? TransferFailure.OTP_REQUIRED : TransferFailure.FACE_REQUIRED));
            }
            PaymentResult<String> result = service.pay(command, () -> createSaving(request, source, rate, today));
            if (!result.isSuccess()) {
                return fromFailure(result);
            }
            return new Outcome(result.getTransaction(), result.getValue(), null);
        });
    }

    /** Ghi nhận thất bại ở bước xác thực (sai Smart OTP quá số lần, hết lượt quét mặt): không chạm đến tiền. */
    @NonNull
    public Outcome fail(@NonNull Request request, @NonNull TransferFailure failure) {
        try {
            return ledger.atomically(() -> {
                Transaction prior = ledger.findTransaction(request.txnId + "-out");
                if (prior != null) {
                    return replay(prior);
                }
                return fromFailure(service.<String>recordPaymentFailure(command(request, AuthMethod.OTP), failure));
            });
        } catch (LedgerUnavailableException e) {
            return new Outcome(null, null, TransferFailure.UNAVAILABLE);
        }
    }

    private PaymentCommand command(Request request, AuthMethod method) {
        return new PaymentCommand(request.txnId, request.ownerUid, request.sourceNumber, request.amount, OPEN_FEE,
                Transaction.Type.SAVING_OPEN,
                "Mở sổ " + nameFor(request.termMonths).toLowerCase(java.util.Locale.ROOT) + " "
                        + Money.format(request.amount), null, method);
    }

    /** Chạy trong {@code pay} sau khi hợp lệ và trước khi trừ tiền: tạo sổ mới với gốc đúng bằng số tiền bị trừ. */
    private String createSaving(Request request, Account source, InterestRate rate, LocalDate today) {
        for (int attempt = 0; attempt < NUMBER_RETRIES; attempt++) {
            String number = AccountNumberGenerator.generate(random, n -> ledger.findAccount(n) != null);
            if (ledger.findAccount(number) != null) {
                continue;
            }
            ledger.saveAccount(Account.saving(number, request.ownerUid, nameFor(request.termMonths), request.amount,
                    rate.getAnnualRatePercent(), request.termMonths,
                    SavingInterestRule.maturityDate(today, request.termMonths),
                    new SavingTerms(today, source.getNumber(), request.amount, false)));
            return number;
        }
        throw new IllegalStateException("Không cấp được số sổ tiết kiệm duy nhất");
    }

    private Outcome replay(Transaction prior) {
        if (prior.getStatus() == Transaction.Status.SUCCESS) {
            return new Outcome(prior, null, null);
        }
        return new Outcome(prior, null, prior.getFailure() == null ? TransferFailure.SYSTEM_ERROR : prior.getFailure());
    }

    private static Outcome fromFailure(PaymentResult<String> result) {
        TransferFailure failure = result.getFailure() == null ? TransferFailure.SYSTEM_ERROR : result.getFailure();
        return new Outcome(result.getTransaction(), null, failure);
    }
}
