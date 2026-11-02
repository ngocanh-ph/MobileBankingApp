package com.example.mobilebanking.domain.usecase.officer;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.Customer;
import com.example.mobilebanking.domain.model.officer.OfficerError;
import com.example.mobilebanking.domain.model.officer.OfficerResult;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;
import com.example.mobilebanking.domain.repository.officer.CustomerRepository;
import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import com.example.mobilebanking.domain.usecase.banking.TransactionService;
import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.rules.banking.LoanSchedulers;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountStatus;
import com.example.mobilebanking.domain.model.banking.AccountType;
import com.example.mobilebanking.domain.model.identity.AuthMethod;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.LoanTerms;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;
import com.example.mobilebanking.domain.rules.banking.AccountNumberGenerator;
import com.example.mobilebanking.domain.rules.identity.RoleGuard;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Cán bộ lập khoản vay thế chấp cho khách đã eKYC: sinh lịch trả nợ theo phương pháp đã chọn (Strategy), tạo
 * tài khoản MORTGAGE với dư nợ bằng số tiền vay và lưu danh sách {@link Installment} một lần. Ngày bắt đầu là hôm
 * nay. Giải ngân: cộng số tiền vay vào tài khoản trả nợ bằng giao dịch DEPOSIT "Giải ngân khoản vay <số tài khoản
 * vay>" (có lịch sử, thông báo cho khách). Ghi audit log CREATE_LOAN và DEPOSIT.
 */
public class CreateLoanUseCase {

    private static final int NUMBER_RETRIES = 5;

    public static final String DISBURSEMENT_DESCRIPTION_PREFIX = "Giải ngân khoản vay ";

    /** Khoản vay vừa lập: tài khoản, lịch trả nợ và giao dịch giải ngân. */
    public static final class Result {
        private final Account account;
        private final List<Installment> installments;
        private final Transaction disbursement;

        Result(@NonNull Account account, @NonNull List<Installment> installments,
               @NonNull Transaction disbursement) {
            this.account = account;
            this.installments = installments;
            this.disbursement = disbursement;
        }

        /** Giao dịch DEPOSIT cộng tiền giải ngân vào tài khoản trả nợ. */
        @NonNull
        public Transaction getDisbursement() {
            return disbursement;
        }

        @NonNull
        public Account getAccount() {
            return account;
        }

        @NonNull
        public List<Installment> getInstallments() {
            return installments;
        }
    }

    private final AccountRepository accounts;
    private final CustomerRepository customers;
    private final TransactionService transactions;
    private final AuditTrail audit;
    private final Clock clock;
    private final Random random;

    public CreateLoanUseCase(@NonNull AccountRepository accounts, @NonNull CustomerRepository customers,
                             @NonNull AuditLogRepository auditLogs, @NonNull TransactionService transactions,
                             @NonNull Clock clock, @NonNull Random random) {
        this.accounts = accounts;
        this.customers = customers;
        this.transactions = transactions;
        this.audit = new AuditTrail(auditLogs, clock);
        this.clock = clock;
        this.random = random;
    }

    /** Ngày bắt đầu khoản vay: hôm nay theo giờ Việt Nam. */
    @NonNull
    public LocalDate today() {
        return DateUtils.toLocalDate(clock.instant());
    }

    @NonNull
    public OfficerResult<Result> execute(@NonNull User actor, @NonNull String customerUid, @NonNull LoanTerms terms,
                                         @NonNull String repayAccountNumber) {
        if (!RoleGuard.canAccessOfficer(actor)) {
            return OfficerResult.fail(OfficerError.FORBIDDEN);
        }
        Customer customer = customers.findByUid(customerUid);
        if (customer == null) {
            return OfficerResult.fail(OfficerError.CUSTOMER_NOT_FOUND);
        }
        if (!customer.isEligibleForAccounts()) {
            return OfficerResult.fail(OfficerError.CUSTOMER_NOT_ELIGIBLE);
        }
        Account repay = accounts.findAccountNow(repayAccountNumber);
        if (repay == null || !repay.getOwnerUid().equals(customerUid) || repay.getType() != AccountType.CHECKING
                || repay.getStatus() != AccountStatus.ACTIVE) {
            return OfficerResult.fail(OfficerError.REPAY_ACCOUNT_INVALID);
        }

        LoanTerms actual = terms.withStartDate(today());
        List<Installment> schedule = LoanSchedulers.generate(actual);
        Installment first = schedule.get(0);

        for (int attempt = 0; attempt < NUMBER_RETRIES; attempt++) {
            String number = AccountNumberGenerator.generate(random, n -> accounts.findAccountNow(n) != null);
            Account loan = Account.mortgage(number, customerUid, "Vay thế chấp", actual, repayAccountNumber,
                    first.getDueDate(), first.getTotal());
            if (accounts.createAccount(loan)) {
                accounts.saveInstallments(number, schedule);
                Map<String, String> after = new LinkedHashMap<>();
                after.put("ownerCif", customer.getCif());
                after.put("principal", Long.toString(actual.getPrincipal()));
                after.put("annualRatePercent", Double.toString(actual.getAnnualRatePercent()));
                after.put("termYears", Integer.toString(actual.getTermYears()));
                after.put("method", actual.getMethod().name());
                after.put("frequency", actual.getFrequency().name());
                after.put("repayAccount", repayAccountNumber);
                audit.recordCreate(actor.getId(), AuditAction.CREATE_LOAN, number, after);
                Transaction disbursement = transactions.deposit("disb-" + number, repayAccountNumber,
                        actual.getPrincipal(), DISBURSEMENT_DESCRIPTION_PREFIX + number, AuthMethod.OFFICER);
                audit.recordDeposit(actor.getId(), disbursement);
                return OfficerResult.ok(new Result(loan, schedule, disbursement));
            }
        }
        return OfficerResult.fail(OfficerError.ACCOUNT_NUMBER_UNAVAILABLE);
    }
}
