package com.example.mobilebanking.domain.usecase.account;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.account.SavingTerms;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.OfficerError;
import com.example.mobilebanking.domain.model.system.OfficerResult;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.rules.AccountNumberGenerator;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.domain.rules.SavingInterestRule;
import com.example.mobilebanking.domain.service.audit.AuditTrail;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Cán bộ mở tài khoản thanh toán hoặc tiết kiệm cho khách đã eKYC. Sinh số tài khoản 10 chữ số duy nhất, lãi suất
 * tiết kiệm lấy từ {@link InterestRateRepository} và chốt tại ngày gửi. Số tiền ban đầu là tiền mặt nộp ở quầy
 * qua {@link TransactionService#deposit}: tài khoản tạo với số dư 0 rồi được cộng tiền bằng giao dịch DEPOSIT
 * "Nạp tiền ban đầu tại quầy" (có lịch sử và thông báo). Ghi audit log CREATE_ACCOUNT và DEPOSIT. Khoản vay đi
 * qua {@link CreateLoanUseCase}.
 */
public class OpenAccountUseCase {

    public static final String INITIAL_DEPOSIT_DESCRIPTION = "Nạp tiền ban đầu tại quầy";

    private static final int NUMBER_RETRIES = 5;

    /** Yêu cầu mở tài khoản. {@code termMonths} chỉ dùng cho tiết kiệm. */
    public static final class Request {
        private final String customerUid;
        private final AccountType type;
        private final long initialAmount;
        private final int termMonths;

        public Request(@NonNull String customerUid, @NonNull AccountType type, long initialAmount, int termMonths) {
            this.customerUid = customerUid;
            this.type = type;
            this.initialAmount = initialAmount;
            this.termMonths = termMonths;
        }

        @NonNull
        public String getCustomerUid() {
            return customerUid;
        }

        @NonNull
        public AccountType getType() {
            return type;
        }

        public long getInitialAmount() {
            return initialAmount;
        }

        public int getTermMonths() {
            return termMonths;
        }
    }

    private final AccountRepository accounts;
    private final CustomerRepository customers;
    private final InterestRateRepository rates;
    private final TransactionService transactions;
    private final AuditTrail audit;
    private final Clock clock;
    private final Random random;

    public OpenAccountUseCase(@NonNull AccountRepository accounts, @NonNull CustomerRepository customers,
                              @NonNull InterestRateRepository rates, @NonNull AuditLogRepository auditLogs,
                              @NonNull TransactionService transactions, @NonNull Clock clock,
                              @NonNull Random random) {
        this.accounts = accounts;
        this.customers = customers;
        this.rates = rates;
        this.transactions = transactions;
        this.audit = new AuditTrail(auditLogs, clock);
        this.clock = clock;
        this.random = random;
    }

    @NonNull
    public OfficerResult<Account> execute(@NonNull User actor, @NonNull Request request) {
        if (!RoleGuard.canAccessOfficer(actor)) {
            return OfficerResult.fail(OfficerError.FORBIDDEN);
        }
        Customer customer = customers.findByUid(request.getCustomerUid());
        if (customer == null) {
            return OfficerResult.fail(OfficerError.CUSTOMER_NOT_FOUND);
        }
        if (!customer.isEligibleForAccounts()) {
            return OfficerResult.fail(OfficerError.CUSTOMER_NOT_ELIGIBLE);
        }
        if (request.getInitialAmount() < 0) {
            return OfficerResult.fail(OfficerError.INVALID_AMOUNT);
        }

        LocalDate today = DateUtils.toLocalDate(clock.instant());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("ownerCif", customer.getCif());
        after.put("type", request.getType().name());
        after.put("balance", Long.toString(request.getInitialAmount()));

        switch (request.getType()) {
            case CHECKING:
                return create(actor, after, request, customer, "Thanh toán", today, null);
            case SAVING:
                if (request.getInitialAmount() < SavingInterestRule.MIN_DEPOSIT) {
                    return OfficerResult.fail(OfficerError.BELOW_MIN_DEPOSIT);
                }
                // Kỳ hạn 0 là "Không kỳ hạn": chỉ để cán bộ chỉnh lãi suất, chưa mở được sổ loại này
                InterestRate rate = request.getTermMonths() > 0 ? rates.find(request.getTermMonths()) : null;
                if (rate == null) {
                    return OfficerResult.fail(OfficerError.RATE_NOT_FOUND);
                }
                after.put("termMonths", Integer.toString(request.getTermMonths()));
                after.put("annualRatePercent", Double.toString(rate.getAnnualRatePercent()));
                return create(actor, after, request, customer, "Tiết kiệm " + request.getTermMonths() + " tháng",
                        today, rate);
            default:
                return OfficerResult.fail(OfficerError.INVALID_ACCOUNT_TYPE);
        }
    }

    @NonNull
    private OfficerResult<Account> create(@NonNull User actor, @NonNull Map<String, String> after,
                                          @NonNull Request request, @NonNull Customer customer,
                                          @NonNull String name, @NonNull LocalDate today,
                                          @Nullable InterestRate rate) {
        for (int attempt = 0; attempt < NUMBER_RETRIES; attempt++) {
            String number = AccountNumberGenerator.generate(random, n -> accounts.findAccountNow(n) != null);
            // Tạo với số dư 0; tiền nạp ban đầu vào bằng giao dịch DEPOSIT để có lịch sử và dấu vết
            // Sổ tiết kiệm tạo với số dư 0 nhưng ghi sẵn gốc ban đầu, để sổ đã tất toán vẫn biết đã gửi bao nhiêu
            Account opened = rate == null
                    ? Account.checking(number, customer.getUid(), name, 0)
                    : Account.saving(number, customer.getUid(), name, 0,
                            rate.getAnnualRatePercent(), request.getTermMonths(),
                            SavingInterestRule.maturityDate(today, request.getTermMonths()),
                            new SavingTerms(today, null, request.getInitialAmount(), false));
            // Tài khoản mở tại quầy ghi nhận chi nhánh của cán bộ thực hiện
            Account account = opened.withOpening(null, actor.getBranchId());
            if (accounts.createAccount(account)) {
                audit.recordCreate(actor.getId(), AuditAction.CREATE_ACCOUNT, number, after);
                if (request.getInitialAmount() > 0) {
                    Transaction deposit = transactions.deposit("init-" + number, number,
                            request.getInitialAmount(), INITIAL_DEPOSIT_DESCRIPTION, AuthMethod.OFFICER);
                    audit.recordDeposit(actor.getId(), deposit);
                    account = accounts.findAccountNow(number);
                }
                return OfficerResult.ok(account);
            }
        }
        return OfficerResult.fail(OfficerError.ACCOUNT_NUMBER_UNAVAILABLE);
    }
}
