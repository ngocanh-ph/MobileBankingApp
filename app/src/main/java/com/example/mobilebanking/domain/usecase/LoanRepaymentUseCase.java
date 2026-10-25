package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountStatus;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.AuthMethod;
import com.example.mobilebanking.domain.model.Installment;
import com.example.mobilebanking.domain.model.InstallmentStatus;
import com.example.mobilebanking.domain.model.LoanStatus;
import com.example.mobilebanking.domain.model.Notification;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.model.TransferFailure;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.rules.BiometricRule;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Trả nợ khoản vay thế chấp (Security and Data Model, B8 quyết định 1). "Trả nợ kỳ này" đi qua ĐÚNG pipeline chuẩn
 * {@link TransactionService#pay} (type LOAN_REPAYMENT, hạn mức, Smart OTP và khuôn mặt theo {@link BiometricRule},
 * idempotency theo txnId): app không bao giờ tự trừ tiền ngầm. Chỉ được trả kỳ chưa trả sớm nhất. Khi trả thành công,
 * trong cùng khối nguyên tử: kỳ chuyển PAID, dư nợ giảm theo gốc của kỳ, kỳ tới và số tiền kỳ tới được cập nhật.
 * Ngoài ra {@link #refreshStatuses} (gọi khi mở app) đánh dấu kỳ quá hạn OVERDUE và tạo thông báo nhắc nợ.
 */
public final class LoanRepaymentUseCase {

    /** Nhắc nợ khi kỳ tới đến hạn trong vòng bao nhiêu ngày. */
    public static final int DUE_SOON_DAYS = 3;
    /** Phí trả nợ: miễn phí. */
    public static final long REPAYMENT_FEE = 0;

    /** Yêu cầu trả nợ từ giao diện; {@code otpVerified}/{@code faceVerified} là các bước xác thực đã làm. */
    public static final class Request {
        private final String txnId;
        private final String ownerUid;
        private final String loanNumber;
        private final int installmentNo;
        private final boolean otpVerified;
        private final boolean faceVerified;
        private final boolean newDevice;
        private final boolean fingerprint;

        public Request(@NonNull String txnId, @NonNull String ownerUid, @NonNull String loanNumber, int installmentNo,
                       boolean otpVerified, boolean faceVerified, boolean newDevice) {
            this(txnId, ownerUid, loanNumber, installmentNo, otpVerified, faceVerified, newDevice, false);
        }

        private Request(@NonNull String txnId, @NonNull String ownerUid, @NonNull String loanNumber, int installmentNo,
                        boolean otpVerified, boolean faceVerified, boolean newDevice, boolean fingerprint) {
            this.fingerprint = fingerprint;
            this.txnId = txnId;
            this.ownerUid = ownerUid;
            this.loanNumber = loanNumber;
            this.installmentNo = installmentNo;
            this.otpVerified = otpVerified;
            this.faceVerified = faceVerified;
            this.newDevice = newDevice;
        }

        /** Bản sao đánh dấu bước sinh trắc đã làm bằng vân tay (ghi OTP_FINGERPRINT). */
        @NonNull
        public Request withFingerprint(boolean value) {
            return new Request(txnId, ownerUid, loanNumber, installmentNo, otpVerified, faceVerified, newDevice, value);
        }
    }

    /** Kết quả: thành công kèm giao dịch và kỳ vừa trả, hoặc thất bại kèm lý do. */
    public static final class Outcome {
        private final Transaction transaction;
        private final Installment installment;
        private final TransferFailure failure;

        private Outcome(@Nullable Transaction transaction, @Nullable Installment installment,
                        @Nullable TransferFailure failure) {
            this.transaction = transaction;
            this.installment = installment;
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
        public Installment getInstallment() {
            return installment;
        }

        @Nullable
        public TransferFailure getFailure() {
            return failure;
        }
    }

    private final TransferLedger ledger;
    private final AccountRepository accounts;
    private final TransactionService service;
    private final Clock clock;

    public LoanRepaymentUseCase(@NonNull TransferLedger ledger, @NonNull AccountRepository accounts,
                                @NonNull TransactionService service, @NonNull Clock clock) {
        this.ledger = ledger;
        this.accounts = accounts;
        this.service = service;
        this.clock = clock;
    }

    /** Kỳ chưa trả sớm nhất (PENDING hoặc OVERDUE), null nếu đã trả hết. */
    @Nullable
    public static Installment nextUnpaid(@NonNull List<Installment> schedule) {
        for (Installment installment : schedule) {
            if (installment.getStatus() != InstallmentStatus.PAID) {
                return installment;
            }
        }
        return null;
    }

    /** Kỳ chưa trả sớm nhất của một khoản vay (đọc từ sổ cái), null nếu đã trả hết hoặc chưa có lịch. */
    @Nullable
    public Installment findNextUnpaid(@NonNull String loanNumber) {
        return nextUnpaid(ledger.findInstallments(loanNumber));
    }

    /** Số kỳ đã trả. */
    public static int paidCount(@NonNull List<Installment> schedule) {
        int count = 0;
        for (Installment installment : schedule) {
            if (installment.getStatus() == InstallmentStatus.PAID) {
                count++;
            }
        }
        return count;
    }

    /** Phương thức xác thực cần cho một lần trả nợ (số tiền là tổng kỳ tới). */
    @NonNull
    public java.util.Set<BiometricRule.Reason> authReasons(@NonNull Account loan, long amount, @NonNull Policy policy,
                                                           boolean newDevice) {
        Account source = repayAccountOf(loan);
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        long dailyUsed = source == null ? 0 : source.getEffectiveDailyUsed(today);
        return new BiometricRule(policy).reasons(amount, dailyUsed, newDevice);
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
                return replay(prior, request);
            }
            Account loan = ledger.findAccount(request.loanNumber);
            if (loan == null || loan.getType() != AccountType.MORTGAGE
                    || !loan.getOwnerUid().equals(request.ownerUid)) {
                return new Outcome(null, null, TransferFailure.LOAN_NOT_FOUND);
            }
            Account source = repayAccountOf(loan);
            List<Installment> schedule = ledger.findInstallments(loan.getNumber());
            Installment target = nextUnpaid(schedule);
            if (source == null || target == null || target.getNo() != request.installmentNo) {
                return new Outcome(null, null, source == null ? TransferFailure.ACCOUNT_NOT_FOUND
                        : TransferFailure.INSTALLMENT_NOT_PAYABLE);
            }
            Instant now = clock.instant();
            LocalDate today = DateUtils.toLocalDate(now);
            long amount = target.getTotal();
            boolean needFace = new BiometricRule(policy)
                    .requiresBiometric(amount, source.getEffectiveDailyUsed(today), request.newDevice);
            AuthMethod method = request.faceVerified && request.fingerprint ? AuthMethod.OTP_FINGERPRINT
                    : needFace || request.faceVerified ? AuthMethod.OTP_FACE : AuthMethod.OTP;
            PaymentCommand command = command(request, source, amount, target, method);

            if (!request.otpVerified) {
                return fromFailure(service.<Installment>recordPaymentFailure(command, TransferFailure.OTP_REQUIRED));
            }
            if (needFace && !request.faceVerified) {
                return fromFailure(service.<Installment>recordPaymentFailure(command, TransferFailure.FACE_REQUIRED));
            }
            PaymentResult<Installment> result = service.pay(command, () -> applyPayment(loan, schedule, target));
            if (!result.isSuccess()) {
                return fromFailure(result);
            }
            return new Outcome(result.getTransaction(), result.getValue(), null);
        });
    }

    /** Ghi nhận thất bại ở bước xác thực (sai Smart OTP quá số lần): không chạm đến tiền. */
    @NonNull
    public Outcome fail(@NonNull Request request, @NonNull TransferFailure failure) {
        try {
            return doFail(request, failure);
        } catch (LedgerUnavailableException e) {
            return new Outcome(null, null, TransferFailure.UNAVAILABLE);
        }
    }

    private Outcome doFail(Request request, TransferFailure failure) {
        return ledger.atomically(() -> {
            Transaction prior = ledger.findTransaction(request.txnId + "-out");
            if (prior != null) {
                return replay(prior, request);
            }
            Account loan = ledger.findAccount(request.loanNumber);
            Account source = loan == null ? null : repayAccountOf(loan);
            Installment target = loan == null ? null : nextUnpaid(ledger.findInstallments(loan.getNumber()));
            if (loan == null || source == null || target == null || !loan.getOwnerUid().equals(request.ownerUid)) {
                return new Outcome(null, null, failure);
            }
            PaymentCommand command = command(request, source, target.getTotal(), target, AuthMethod.OTP);
            return fromFailure(service.<Installment>recordPaymentFailure(command, failure));
        });
    }

    private PaymentCommand command(Request request, Account source, long amount, Installment target,
                                   AuthMethod method) {
        return new PaymentCommand(request.txnId, request.ownerUid, source.getNumber(), amount, REPAYMENT_FEE,
                Transaction.Type.LOAN_REPAYMENT, "Trả nợ kỳ " + target.getNo() + " khoản vay " + request.loanNumber,
                null, method);
    }

    /** Chạy trong {@code pay} sau khi hợp lệ và trước khi trừ tiền: ghi nhận kỳ đã trả và cập nhật khoản vay. */
    private Installment applyPayment(Account loan, List<Installment> schedule, Installment target) {
        List<Installment> updated = new ArrayList<>(schedule);
        Installment paid = target.withStatus(InstallmentStatus.PAID);
        updated.set(target.getNo() - 1, paid);
        ledger.saveInstallments(loan.getNumber(), updated);
        Installment next = nextUnpaid(updated);
        if (next == null) {
            ledger.saveAccount(loan.withLoanProgress(0, null, null, LoanStatus.PAID_OFF));
        } else {
            ledger.saveAccount(loan.withLoanProgress(paid.getBalanceAfter(), next.getDueDate(), next.getTotal(),
                    anyOverdue(updated) ? LoanStatus.OVERDUE : LoanStatus.CURRENT));
        }
        return paid;
    }

    private Outcome replay(Transaction prior, Request request) {
        if (prior.getStatus() == Transaction.Status.SUCCESS) {
            Installment paid = null;
            for (Installment installment : ledger.findInstallments(request.loanNumber)) {
                if (installment.getNo() == request.installmentNo) {
                    paid = installment;
                }
            }
            return new Outcome(prior, paid, null);
        }
        return new Outcome(prior, null, prior.getFailure() == null ? TransferFailure.SYSTEM_ERROR : prior.getFailure());
    }

    private static Outcome fromFailure(PaymentResult<Installment> result) {
        TransferFailure failure = result.getFailure() == null ? TransferFailure.SYSTEM_ERROR : result.getFailure();
        return new Outcome(result.getTransaction(), null, failure);
    }

    /** Tài khoản thanh toán dùng để trả nợ: repayAccount của khoản vay, hoặc tài khoản thanh toán đầu tiên của chủ. */
    @Nullable
    private Account repayAccountOf(Account loan) {
        String chosen = loan.getRepayAccount();
        if (chosen != null) {
            Account account = ledger.findAccount(chosen);
            if (account != null && account.getOwnerUid().equals(loan.getOwnerUid())) {
                return account;
            }
        }
        for (Account account : accounts.findAccountsByOwner(loan.getOwnerUid())) {
            if (account.getType() == AccountType.CHECKING && account.getStatus() == AccountStatus.ACTIVE) {
                return ledger.findAccount(account.getNumber());
            }
        }
        return null;
    }

    private static boolean anyOverdue(List<Installment> schedule) {
        for (Installment installment : schedule) {
            if (installment.getStatus() == InstallmentStatus.OVERDUE) {
                return true;
            }
        }
        return false;
    }

    // ---- Khi mở app: kỳ quá hạn và nhắc nợ ----

    /**
     * Gọi khi khách mở app. Kỳ PENDING đã qua ngày đến hạn đổi thành OVERDUE (khoản vay thành OVERDUE) và tạo thông báo
     * LOAN_OVERDUE; kỳ chưa trả sớm nhất sắp đến hạn trong {@link #DUE_SOON_DAYS} ngày thì tạo LOAN_DUE_SOON. Mỗi thông
     * báo chỉ tạo một lần (id cố định theo khoản vay và kỳ). Không bao giờ tự trừ tiền. Trả số thông báo mới tạo.
     */
    public int refreshStatuses(@NonNull String ownerUid) {
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        int created = 0;
        for (Account listed : accounts.findAccountsByOwner(ownerUid)) {
            if (listed.getType() != AccountType.MORTGAGE) {
                continue;
            }
            try {
                created += ledger.<Integer>atomically(() -> refreshOne(listed.getNumber(), today));
            } catch (LedgerUnavailableException e) {
                // mất mạng: lần mở app sau sẽ làm lại (idempotent)
                break;
            }
        }
        return created;
    }

    private int refreshOne(String loanNumber, LocalDate today) {
        Account loan = ledger.findAccount(loanNumber);
        if (loan == null || loan.getLoanStatus() == LoanStatus.PAID_OFF) {
            return 0;
        }
        List<Installment> schedule = ledger.findInstallments(loanNumber);
        if (schedule.isEmpty()) {
            return 0;
        }
        Instant now = clock.instant();
        int created = 0;
        boolean changed = false;
        for (int i = 0; i < schedule.size(); i++) {
            Installment installment = schedule.get(i);
            if (installment.getStatus() == InstallmentStatus.PENDING && installment.getDueDate().isBefore(today)) {
                installment = installment.withStatus(InstallmentStatus.OVERDUE);
                schedule.set(i, installment);
                changed = true;
            }
            if (installment.getStatus() == InstallmentStatus.OVERDUE) {
                created += notifyOnce(loan, "ntf-loan-" + loanNumber + "-" + installment.getNo() + "-overdue",
                        Notification.Type.LOAN_OVERDUE, "Khoản vay quá hạn",
                        "Kỳ " + installment.getNo() + " của khoản vay " + loan.getName() + " đã quá hạn từ "
                                + DateUtils.formatDate(installment.getDueDate()) + ", số tiền "
                                + Money.format(installment.getTotal()) + ".", now);
            }
        }
        Installment next = nextUnpaid(schedule);
        if (next != null && next.getStatus() == InstallmentStatus.PENDING && !next.getDueDate().isBefore(today)
                && !next.getDueDate().isAfter(today.plusDays(DUE_SOON_DAYS))) {
            created += notifyOnce(loan, "ntf-loan-" + loanNumber + "-" + next.getNo() + "-soon",
                    Notification.Type.LOAN_DUE_SOON, "Sắp đến kỳ trả nợ",
                    "Kỳ " + next.getNo() + " của khoản vay " + loan.getName() + " đến hạn ngày "
                            + DateUtils.formatDate(next.getDueDate()) + ", số tiền " + Money.format(next.getTotal())
                            + ".", now);
        }
        if (changed) {
            ledger.saveInstallments(loanNumber, schedule);
        }
        LoanStatus status = anyOverdue(schedule) ? LoanStatus.OVERDUE : LoanStatus.CURRENT;
        if (loan.getLoanStatus() != status || changed) {
            ledger.saveAccount(loan.withLoanProgress(loan.getBalance(),
                    next == null ? null : next.getDueDate(), next == null ? null : next.getTotal(), status));
        }
        return created;
    }

    private int notifyOnce(Account loan, String id, Notification.Type type, String title, String body, Instant now) {
        if (ledger.hasNotification(loan.getOwnerUid(), id)) {
            return 0;
        }
        ledger.addNotification(loan.getOwnerUid(), new Notification(id, type, title, body, now, false,
                "account/" + loan.getNumber()));
        return 1;
    }
}
