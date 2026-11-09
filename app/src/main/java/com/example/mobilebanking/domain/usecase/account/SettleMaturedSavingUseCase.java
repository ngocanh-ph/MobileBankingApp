package com.example.mobilebanking.domain.usecase.account;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.rules.InterestCalculator;
import com.example.mobilebanking.domain.service.saving.DemandRate;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Đáo hạn lười (Security and Data Model, B8 quyết định 2) và tất toán trước hạn của sổ tiết kiệm. Khi khách mở app,
 * sổ nào đã đến ngày đáo hạn mà chưa tất toán thì tạo giao dịch INTEREST_CREDIT trả gốc cộng lãi về tài khoản nhận
 * tiền, đánh dấu sổ đã tất toán và tạo thông báo SAVING_MATURED. Mọi dòng tiền đi qua {@link TransactionService#credit}
 * trong cùng khối nguyên tử với việc đổi trạng thái sổ; txnId cố định theo số sổ ("settle-<số sổ>") nên gọi lại
 * (mở app nhiều lần, hai luồng song song) không bao giờ trả hai lần.
 */
public final class SettleMaturedSavingUseCase {

    /** Kết quả tất toán một sổ. */
    public static final class Settlement {
        private final Transaction transaction;
        private final long principal;
        private final long interest;

        Settlement(@NonNull Transaction transaction, long principal, long interest) {
            this.transaction = transaction;
            this.principal = principal;
            this.interest = interest;
        }

        @NonNull
        public Transaction getTransaction() {
            return transaction;
        }

        public long getPrincipal() {
            return principal;
        }

        public long getInterest() {
            return interest;
        }

        public long getTotal() {
            return principal + interest;
        }
    }

    /** Lý do không tất toán được. */
    public enum Error {
        NOT_FOUND, ALREADY_SETTLED, NO_PAYOUT_ACCOUNT, NOT_YOUR_ACCOUNT, OTP_REQUIRED,
        /** Rút một phần: số tiền phải dương và nhỏ hơn gốc còn lại. */
        INVALID_AMOUNT,
        /** Rút một phần: gốc còn lại sẽ dưới mức tối thiểu để duy trì sổ ({@code MIN_SAVING_BALANCE}). */
        BELOW_MIN_REMAINING,
        /** Sổ cái không phản hồi (mất mạng...): chưa có thay đổi nào, thử lại sau. */
        UNAVAILABLE
    }

    /** Kết quả tất toán trước hạn: thành công hoặc lỗi. */
    public static final class EarlyResult {
        private final Settlement settlement;
        private final Error error;

        EarlyResult(@Nullable Settlement settlement, @Nullable Error error) {
            this.settlement = settlement;
            this.error = error;
        }

        public boolean isSuccess() {
            return settlement != null;
        }

        @Nullable
        public Settlement getSettlement() {
            return settlement;
        }

        @Nullable
        public Error getError() {
            return error;
        }
    }

    private final TransferLedger ledger;
    private final AccountRepository accounts;
    private final TransactionService service;
    private final InterestRateRepository rates;
    private final Clock clock;

    public SettleMaturedSavingUseCase(@NonNull TransferLedger ledger, @NonNull AccountRepository accounts,
                                      @NonNull TransactionService service, @NonNull InterestRateRepository rates,
                                      @NonNull Clock clock) {
        this.ledger = ledger;
        this.accounts = accounts;
        this.service = service;
        this.rates = rates;
        this.clock = clock;
    }

    /** Mã giao dịch cố định của việc tất toán một sổ (idempotency key). */
    @NonNull
    public static String txnIdFor(@NonNull String savingNumber) {
        return "settle-" + savingNumber;
    }

    /** Đáo hạn mọi sổ của khách đã đến hạn; trả danh sách sổ vừa được tất toán lần này (rỗng nếu không có). */
    @NonNull
    public List<Settlement> settleMatured(@NonNull String ownerUid) {
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        List<Settlement> done = new ArrayList<>();
        for (Account account : accounts.findAccountsByOwner(ownerUid)) {
            if (account.getType() != AccountType.SAVING || account.isSettled() || account.getMaturityDate() == null
                    || account.getMaturityDate().isAfter(today)) {
                continue;
            }
            EarlyResult result = settle(ownerUid, account.getNumber(), false, null);
            if (result.isSuccess()) {
                done.add(result.getSettlement());
            }
        }
        return done;
    }

    /**
     * Tất toán trước hạn: lãi tính theo lãi suất không kỳ hạn (interestRates kỳ hạn 0, mặc định theo policy) trên số ngày đã gửi thực tế. Tiền chỉ chuyển từ sổ
     * về tài khoản thanh toán của CHÍNH khách nên chỉ cần Smart OTP, KHÔNG áp BiometricRule (xem Product Definition mục 5):
     * thiếu OTP thì từ chối và không động đến tiền.
     */
    @NonNull
    public EarlyResult settleEarly(@NonNull String ownerUid, @NonNull String savingNumber, @NonNull Policy policy,
                                   boolean otpVerified) {
        if (!otpVerified) {
            return new EarlyResult(null, Error.OTP_REQUIRED);
        }
        return settle(ownerUid, savingNumber, true, new EarlyContext(policy, AuthMethod.OTP));
    }

    /**
     * Rút một phần sổ tiết kiệm về tài khoản thanh toán của chính khách (Figma V3: Rút từ tiết kiệm). Phần rút tính lãi
     * không kỳ hạn trên số ngày đã gửi (giống tất toán trước hạn), phần còn lại giữ nguyên lãi suất và kỳ hạn. Số rút
     * phải dương và nhỏ hơn gốc (rút hết thì dùng tất toán). {@code txnId} do người gọi sinh theo từng lượt xác thực:
     * gửi lại cùng mã trả đúng giao dịch cũ, không trừ gốc hai lần.
     */
    @NonNull
    public EarlyResult withdrawPartial(@NonNull String txnId, @NonNull String ownerUid, @NonNull String savingNumber,
                                       long amount, @NonNull Policy policy, boolean otpVerified) {
        if (!otpVerified) {
            return new EarlyResult(null, Error.OTP_REQUIRED);
        }
        try {
            return ledger.atomically(() -> {
                Transaction existing = ledger.findTransaction(txnId + "-in");
                Account saving = ledger.findAccount(savingNumber);
                if (saving == null || saving.getType() != AccountType.SAVING) {
                    return new EarlyResult(null, Error.NOT_FOUND);
                }
                if (!saving.getOwnerUid().equals(ownerUid)) {
                    return new EarlyResult(null, Error.NOT_YOUR_ACCOUNT);
                }
                if (existing != null) {
                    return new EarlyResult(new Settlement(existing, amount, existing.getAmount() - amount), null);
                }
                if (saving.isSettled()) {
                    return new EarlyResult(null, Error.ALREADY_SETTLED);
                }
                if (amount <= 0 || amount >= saving.getBalance()) {
                    return new EarlyResult(null, Error.INVALID_AMOUNT);
                }
                if (!com.example.mobilebanking.domain.rules.SavingInterestRule.leavesEnoughPrincipal(saving.getBalance(),
                        amount)) {
                    return new EarlyResult(null, Error.BELOW_MIN_REMAINING);
                }
                Account payout = payoutAccountFor(saving);
                if (payout == null) {
                    return new EarlyResult(null, Error.NO_PAYOUT_ACCOUNT);
                }
                long interest = partialInterest(saving, amount, policy, DateUtils.toLocalDate(clock.instant()));
                Transaction credit = service.credit(txnId, payout.getNumber(), amount + interest,
                        Transaction.Type.INTEREST_CREDIT, "Rút một phần " + saving.getName(), AuthMethod.OTP,
                        Notification.Type.SAVING_MATURED, "Rút tiền tiết kiệm");
                ledger.saveAccount(saving.afterWithdrawal(amount));
                return new EarlyResult(new Settlement(credit, amount, interest), null);
            });
        } catch (LedgerUnavailableException e) {
            return new EarlyResult(null, Error.UNAVAILABLE);
        }
    }

    /** Lãi của phần rút nếu rút hôm nay (để hiển thị trước khi xác nhận). */
    public long previewPartialInterest(@NonNull Account saving, long amount, @NonNull Policy policy) {
        return partialInterest(saving, amount, policy, DateUtils.toLocalDate(clock.instant()));
    }

    private long partialInterest(Account saving, long amount, Policy policy, LocalDate today) {
        return InterestCalculator.earlyWithdrawalInterest(amount, DemandRate.resolve(rates, policy),
                saving.getAnnualRatePercent(), saving.getSavingStartDate(), saving.getMaturityDate(), today);
    }

    /** Số tiền nhận được nếu tất toán trước hạn hôm nay (để hiển thị trước khi xác nhận). */
    public long previewEarlyInterest(@NonNull Account saving, @NonNull Policy policy) {
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        return earlyInterest(saving, policy, today);
    }

    private static final class EarlyContext {
        final Policy policy;
        final AuthMethod authMethod;

        EarlyContext(Policy policy, AuthMethod authMethod) {
            this.policy = policy;
            this.authMethod = authMethod;
        }
    }

    private EarlyResult settle(String ownerUid, String savingNumber, boolean early, @Nullable EarlyContext context) {
        try {
            return doSettle(ownerUid, savingNumber, early, context);
        } catch (LedgerUnavailableException e) {
            return new EarlyResult(null, Error.UNAVAILABLE);
        }
    }

    private EarlyResult doSettle(String ownerUid, String savingNumber, boolean early,
                                 @Nullable EarlyContext context) {
        return ledger.atomically(() -> {
            String txnId = txnIdFor(savingNumber);
            Account saving = ledger.findAccount(savingNumber);
            if (saving == null || saving.getType() != AccountType.SAVING) {
                return new EarlyResult(null, Error.NOT_FOUND);
            }
            if (!saving.getOwnerUid().equals(ownerUid)) {
                return new EarlyResult(null, Error.NOT_YOUR_ACCOUNT);
            }
            if (saving.isSettled() || ledger.findTransaction(txnId + "-in") != null) {
                return new EarlyResult(null, Error.ALREADY_SETTLED);
            }
            Account payout = payoutAccountFor(saving);
            if (payout == null) {
                return new EarlyResult(null, Error.NO_PAYOUT_ACCOUNT);
            }
            LocalDate today = DateUtils.toLocalDate(clock.instant());
            long principal = saving.getBalance();
            long interest = early ? earlyInterest(saving, context.policy, today) : maturityInterest(saving);
            AuthMethod auth = early ? context.authMethod : AuthMethod.SYSTEM;
            String description = early ? "Tất toán trước hạn " + saving.getName() : "Đáo hạn " + saving.getName();
            Transaction credit = service.credit(txnId, payout.getNumber(), principal + interest,
                    Transaction.Type.INTEREST_CREDIT, description, auth, Notification.Type.SAVING_MATURED,
                    early ? "Tất toán sổ tiết kiệm" : "Tiết kiệm đã đáo hạn");
            ledger.saveAccount(saving.asSettledSaving());
            return new EarlyResult(new Settlement(credit, principal, interest), null);
        });
    }

    private long maturityInterest(Account saving) {
        return InterestCalculator.interestAtMaturity(saving.getBalance(), saving.getAnnualRatePercent(),
                saving.getSavingStartDate(), saving.getTermMonths());
    }

    private long earlyInterest(Account saving, Policy policy, LocalDate today) {
        return InterestCalculator.earlyWithdrawalInterest(saving.getBalance(), DemandRate.resolve(rates, policy),
                saving.getAnnualRatePercent(), saving.getSavingStartDate(), saving.getMaturityDate(), today);
    }

    /** Tài khoản nhận tiền: payoutAccount của sổ nếu còn hoạt động, nếu không thì tài khoản thanh toán đầu tiên của chủ sổ. */
    @Nullable
    private Account payoutAccountFor(Account saving) {
        String chosen = saving.getSavingTerms() == null ? null : saving.getSavingTerms().getPayoutAccount();
        if (chosen != null) {
            Account account = ledger.findAccount(chosen);
            if (account != null && account.getType() == AccountType.CHECKING
                    && account.getStatus() == AccountStatus.ACTIVE
                    && account.getOwnerUid().equals(saving.getOwnerUid())) {
                return account;
            }
        }
        for (Account account : accounts.findAccountsByOwner(saving.getOwnerUid())) {
            if (account.getType() == AccountType.CHECKING && account.getStatus() == AccountStatus.ACTIVE) {
                return ledger.findAccount(account.getNumber());
            }
        }
        return null;
    }

    /** Câu tóm tắt cho thông báo/tài liệu: "50.000.000 ₫ gốc + 1.303.561 ₫ lãi". */
    @NonNull
    public static String describe(@NonNull Settlement settlement) {
        return Money.format(settlement.getPrincipal()) + " gốc + " + Money.format(settlement.getInterest()) + " lãi";
    }
}
