package com.example.mobilebanking.testing;

import com.example.mobilebanking.domain.usecase.officer.CreateCustomerUseCase;
import com.example.mobilebanking.domain.usecase.officer.CreateLoanUseCase;
import com.example.mobilebanking.domain.model.officer.OfficerError;
import com.example.mobilebanking.domain.model.officer.OfficerResult;
import com.example.mobilebanking.domain.usecase.officer.OpenAccountUseCase;
import com.example.mobilebanking.domain.usecase.officer.UpdateInterestRateUseCase;
import com.example.mobilebanking.domain.model.banking.InterestRate;
import com.example.mobilebanking.domain.usecase.banking.TransactionService;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountType;
import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.model.identity.AuthMethod;
import com.example.mobilebanking.domain.model.officer.Customer;
import com.example.mobilebanking.domain.model.officer.CustomerStatus;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.identity.KycStatus;
import com.example.mobilebanking.domain.model.banking.Notification;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.banking.LoanTerms;
import com.example.mobilebanking.domain.model.banking.RepaymentFrequency;
import com.example.mobilebanking.domain.model.banking.RepaymentMethod;
import com.example.mobilebanking.domain.rules.banking.AccountNumberRule;
import com.example.mobilebanking.domain.rules.identity.AuthValidator;
import com.example.mobilebanking.domain.rules.banking.TransferLimitRule;

import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Random;

public class OfficerUseCasesTest {

    private static final String CUSTOMER_UID = "cus-0901234567";

    private Fakes.FakeCustomers customers;
    private Fakes.FakeAccounts accounts;
    private Fakes.FakeRates rates;
    private Fakes.FakeAudit audit;
    private Fakes.FakeKyc kyc;

    private CreateCustomerUseCase createCustomer;
    private OpenAccountUseCase openAccount;
    private CreateLoanUseCase createLoan;
    private UpdateInterestRateUseCase updateRate;
    private TransactionService transactionService;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        accounts = new Fakes.FakeAccounts();
        rates = new Fakes.FakeRates();
        audit = new Fakes.FakeAudit();
        Random random = new Random(11);
        kyc = new Fakes.FakeKyc();
        createCustomer = new CreateCustomerUseCase(customers, kyc, audit, Fakes.CLOCK, random);
        transactionService = new TransactionService(accounts, Fakes.CLOCK,
                new TransferLimitRule(Policy.simulatedDefault()));
        openAccount = new OpenAccountUseCase(accounts, customers, rates, audit, transactionService, Fakes.CLOCK,
                random);
        createLoan = new CreateLoanUseCase(accounts, customers, audit, transactionService, Fakes.CLOCK, random);
        updateRate = new UpdateInterestRateUseCase(rates, audit, accounts, accounts, Fakes.CLOCK);
    }

    private AuditLog auditOf(AuditAction action) {
        for (AuditLog log : audit.logs) {
            if (log.getAction() == action) {
                return log;
            }
        }
        throw new AssertionError("Không có audit log " + action);
    }

    private List<Transaction> historyOf(String accountNumber) {
        List<Transaction> result = new ArrayList<>();
        for (Transaction transaction : accounts.getTransactions()) {
            if (transaction.getAccountNumber().equals(accountNumber)) {
                result.add(transaction);
            }
        }
        return result;
    }

    private Customer addEligibleCustomer() {
        Customer customer = Fakes.customer(CUSTOMER_UID, "0901234567", "079305001234", CustomerStatus.ACTIVE,
                KycStatus.ENROLLED);
        customers.list.add(customer);
        return customer;
    }

    // ---- Tạo khách hàng ----

    @Test
    public void createCustomer_savesActiveEnrolledCustomerWithTempPasswordAndAudits() {
        OfficerResult<CreateCustomerUseCase.Created> result =
                createCustomer.execute(Fakes.OFFICER, Fakes.draft("0901234567", "079305001234"));
        assertTrue(result.isSuccess());
        Customer customer = result.getValue().getCustomer();
        assertEquals("cus-0901234567", customer.getUid());
        assertEquals("0012346", customer.getCif());
        assertEquals(CustomerStatus.ACTIVE, customer.getStatus());
        assertEquals(KycStatus.ENROLLED, customer.getKycStatus());
        assertEquals("off-officer01", customer.getCreatedBy());

        String password = result.getValue().getTempPassword();
        assertNull(AuthValidator.validatePassword(password));
        assertEquals(password, customers.passwords.get(customer.getUid()));

        List<AuditLog> logs = audit.logs; // mới nhất trước
        assertEquals(2, logs.size());
        assertEquals(AuditAction.ENROLL_KYC, logs.get(0).getAction());
        assertEquals(AuditAction.CREATE_CUSTOMER, logs.get(1).getAction());
        assertEquals("off-officer01", logs.get(1).getActorUid());
        assertEquals(customer.getUid(), logs.get(1).getTargetId());
        assertEquals("NONE", logs.get(0).getBefore().get("kycStatus"));
        assertEquals("ENROLLED", logs.get(0).getAfter().get("kycStatus"));
    }

    @Test
    public void createCustomer_neverLogsPasswordOrNationalId() {
        OfficerResult<CreateCustomerUseCase.Created> result =
                createCustomer.execute(Fakes.OFFICER, Fakes.draft("0901234567", "079305001234"));
        String password = result.getValue().getTempPassword();
        for (AuditLog log : audit.logs) {
            assertFalse(log.getBefore().values().contains(password));
            assertFalse(log.getAfter().values().contains(password));
            assertFalse(log.getAfter().values().contains("079305001234"));
        }
    }

    @Test
    public void createCustomer_rejectsDuplicatePhoneAndNationalId() {
        assertTrue(createCustomer.execute(Fakes.OFFICER, Fakes.draft("0901234567", "079305001234")).isSuccess());
        assertEquals(OfficerError.DUPLICATE_PHONE,
                createCustomer.execute(Fakes.OFFICER, Fakes.draft("0901234567", "079305009999")).getError());
        assertEquals(OfficerError.DUPLICATE_NATIONAL_ID,
                createCustomer.execute(Fakes.OFFICER, Fakes.draft("0911111111", "079305001234")).getError());
        assertEquals(1, customers.list.size());
        assertEquals(2, audit.logs.size());
    }

    @Test
    public void createCustomer_issuesIncreasingCifs() {
        Customer first = createCustomer.execute(Fakes.OFFICER, Fakes.draft("0901234567", "079305001234"))
                .getValue().getCustomer();
        Customer second = createCustomer.execute(Fakes.OFFICER, Fakes.draft("0902222222", "079305002222"))
                .getValue().getCustomer();
        assertEquals("0012346", first.getCif());
        assertEquals("0012347", second.getCif());
    }

    @Test
    public void everyOfficerUseCase_refusesCustomerRole() {
        addEligibleCustomer();
        assertEquals(OfficerError.FORBIDDEN,
                createCustomer.execute(Fakes.CUSTOMER_USER, Fakes.draft("0911111111", "079305001111")).getError());
        assertEquals(OfficerError.FORBIDDEN, openAccount.execute(Fakes.CUSTOMER_USER,
                new OpenAccountUseCase.Request(CUSTOMER_UID, AccountType.CHECKING, 0, 0)).getError());
        assertEquals(OfficerError.FORBIDDEN, createLoan.execute(Fakes.CUSTOMER_USER, CUSTOMER_UID, terms(), "x")
                .getError());
        assertEquals(OfficerError.FORBIDDEN, updateRate.execute(Fakes.CUSTOMER_USER, 6, 5.0).getError());
        assertTrue(audit.logs.isEmpty());
        assertTrue(accounts.getAccounts().isEmpty());
    }

    // ---- Mở tài khoản ----

    @Test
    public void openChecking_createsTenDigitAccountWithBalanceAndAudits() {
        Customer customer = addEligibleCustomer();
        OfficerResult<Account> result = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.CHECKING, 2_000_000L, 0));
        assertTrue(result.isSuccess());
        Account account = result.getValue();
        assertTrue(AccountNumberRule.isValidInternal(account.getNumber()));
        assertEquals(AccountType.CHECKING, account.getType());
        assertEquals(2_000_000L, account.getBalance());
        assertEquals(customer.getUid(), account.getOwnerUid());
        assertNotNull(accounts.findAccountNow(account.getNumber()));

        AuditLog log = auditOf(AuditAction.CREATE_ACCOUNT);
        assertEquals(AuditAction.CREATE_ACCOUNT, log.getAction());
        assertEquals(account.getNumber(), log.getTargetId());
        assertEquals("CHECKING", log.getAfter().get("type"));
    }

    @Test
    public void openSaving_usesRateFromRepositoryAndComputesMaturity() {
        Customer customer = addEligibleCustomer();
        Account account = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.SAVING, 50_000_000L, 6)).getValue();
        assertEquals(AccountType.SAVING, account.getType());
        assertEquals(5.2, account.getAnnualRatePercent(), 0.0);
        assertEquals(Integer.valueOf(6), account.getTermMonths());
        assertEquals(LocalDate.of(2027, 4, 17), account.getMaturityDate());
        assertEquals(50_000_000L, account.getBalance());
        assertEquals("5.2", auditOf(AuditAction.CREATE_ACCOUNT).getAfter().get("annualRatePercent"));
    }

    @Test
    public void openSaving_locksRateAtDepositDateEvenIfRateChangesLater() {
        Customer customer = addEligibleCustomer();
        Account account = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.SAVING, 50_000_000L, 6)).getValue();
        assertTrue(updateRate.execute(Fakes.OFFICER, 6, 6.0).isSuccess());
        assertEquals(5.2, accounts.findAccountNow(account.getNumber()).getAnnualRatePercent(), 0.0);
    }

    @Test
    public void openSaving_rejectsBelowMinimumUnknownTermAndNegative() {
        Customer customer = addEligibleCustomer();
        assertEquals(OfficerError.BELOW_MIN_DEPOSIT, openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.SAVING, 999_999L, 6)).getError());
        assertEquals(OfficerError.RATE_NOT_FOUND, openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.SAVING, 5_000_000L, 9)).getError());
        assertEquals(OfficerError.INVALID_AMOUNT, openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.CHECKING, -1, 0)).getError());
        assertTrue(accounts.getAccounts().isEmpty());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void openAccount_refusesUnknownOrNotEnrolledCustomerAndMortgageType() {
        assertEquals(OfficerError.CUSTOMER_NOT_FOUND, openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request("nobody", AccountType.CHECKING, 0, 0)).getError());
        customers.list.add(Fakes.customer("cus-pending", "0987654321", "079199007788", CustomerStatus.PENDING_KYC,
                KycStatus.NONE));
        assertEquals(OfficerError.CUSTOMER_NOT_ELIGIBLE, openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request("cus-pending", AccountType.CHECKING, 0, 0)).getError());
        Customer customer = addEligibleCustomer();
        assertEquals(OfficerError.INVALID_ACCOUNT_TYPE, openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.MORTGAGE, 1_000_000L, 0)).getError());
    }

    @Test
    public void openAccount_generatesUniqueNumbersAcrossManyAccounts() {
        Customer customer = addEligibleCustomer();
        for (int i = 0; i < 300; i++) {
            assertTrue(openAccount.execute(Fakes.OFFICER,
                    new OpenAccountUseCase.Request(customer.getUid(), AccountType.CHECKING, 0, 0)).isSuccess());
        }
        assertEquals(300, accounts.getAccounts().size());
    }

    // ---- Khoản vay ----

    private static LoanTerms terms() {
        return new LoanTerms(500_000_000L, 9, 10, RepaymentMethod.REDUCING_BALANCE, RepaymentFrequency.MONTHLY,
                LocalDate.of(2000, 1, 1));
    }

    private String addRepayAccount(Customer customer) {
        return openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.CHECKING, 1_000_000L, 0))
                .getValue().getNumber();
    }

    @Test
    public void createLoan_buildsMortgageWithScheduleStartingTodayAndAudits() {
        Customer customer = addEligibleCustomer();
        String repay = addRepayAccount(customer);
        OfficerResult<CreateLoanUseCase.Result> result =
                createLoan.execute(Fakes.OFFICER, customer.getUid(), terms(), repay);
        assertTrue(result.isSuccess());

        Account loan = result.getValue().getAccount();
        List<Installment> schedule = result.getValue().getInstallments();
        assertEquals(AccountType.MORTGAGE, loan.getType());
        assertEquals(500_000_000L, loan.getBalance());
        assertEquals(repay, loan.getRepayAccount());
        assertEquals(LocalDate.of(2026, 11, 17), loan.getNextDueDate());
        assertEquals(Long.valueOf(7_916_667L), loan.getNextDueAmount());
        assertEquals(Fakes.TODAY, loan.getLoanTerms().getStartDate());
        assertEquals(120, schedule.size());
        assertEquals(schedule, accounts.installments.get(loan.getNumber()));

        AuditLog log = auditOf(AuditAction.CREATE_LOAN);
        assertEquals(AuditAction.CREATE_LOAN, log.getAction());
        assertEquals(loan.getNumber(), log.getTargetId());
        assertEquals("500000000", log.getAfter().get("principal"));
        assertEquals("REDUCING_BALANCE", log.getAfter().get("method"));
    }

    @Test
    public void createLoan_rejectsBadRepayAccount() {
        Customer customer = addEligibleCustomer();
        String repay = addRepayAccount(customer);
        String savingNumber = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.SAVING, 5_000_000L, 3))
                .getValue().getNumber();
        // Số lạ, tài khoản tiết kiệm (không phải thanh toán), tài khoản của người khác
        assertEquals(OfficerError.REPAY_ACCOUNT_INVALID,
                createLoan.execute(Fakes.OFFICER, customer.getUid(), terms(), "9999999999").getError());
        assertEquals(OfficerError.REPAY_ACCOUNT_INVALID,
                createLoan.execute(Fakes.OFFICER, customer.getUid(), terms(), savingNumber).getError());
        Customer other = Fakes.customer("cus-other", "0922222222", "079305007777", CustomerStatus.ACTIVE,
                KycStatus.ENROLLED);
        customers.list.add(other);
        assertEquals(OfficerError.REPAY_ACCOUNT_INVALID,
                createLoan.execute(Fakes.OFFICER, other.getUid(), terms(), repay).getError());
    }

    @Test
    public void createLoan_refusesCustomerWithoutKyc() {
        customers.list.add(Fakes.customer("cus-pending", "0987654321", "079199007788", CustomerStatus.PENDING_KYC,
                KycStatus.NONE));
        assertEquals(OfficerError.CUSTOMER_NOT_ELIGIBLE,
                createLoan.execute(Fakes.OFFICER, "cus-pending", terms(), "1234567890").getError());
    }

    // ---- Lãi suất ----

    @Test
    public void updateRate_changesRateAndAuditsBeforeAndAfter() {
        OfficerResult<com.example.mobilebanking.domain.model.banking.InterestRate> result =
                updateRate.execute(Fakes.OFFICER, 12, 6.1);
        assertTrue(result.isSuccess());
        assertEquals(6.1, rates.find(12).getAnnualRatePercent(), 0.0);
        assertEquals("off-officer01", rates.find(12).getUpdatedBy());
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.UPDATE_INTEREST_RATE, log.getAction());
        assertEquals("12", log.getTargetId());
        assertEquals("5.8", log.getBefore().get("annualRatePercent"));
        assertEquals("6.1", log.getAfter().get("annualRatePercent"));
    }

    @Test
    public void updateRate_rejectsInvalidValuesAndUnknownTerm() {
        assertEquals(OfficerError.INVALID_RATE, updateRate.execute(Fakes.OFFICER, 6, 0).getError());
        assertEquals(OfficerError.INVALID_RATE, updateRate.execute(Fakes.OFFICER, 6, 25).getError());
        assertEquals(OfficerError.INVALID_RATE, updateRate.execute(Fakes.OFFICER, 6, Double.NaN).getError());
        assertEquals(OfficerError.RATE_NOT_FOUND, updateRate.execute(Fakes.OFFICER, 9, 5.0).getError());
        assertEquals(5.2, rates.find(6).getAnnualRatePercent(), 0.0);
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void rates_haveFiveTermsFromNoTermToTwelveMonths() {
        List<Integer> terms = new ArrayList<>();
        for (com.example.mobilebanking.domain.model.banking.InterestRate rate : rates.getRates()) {
            terms.add(rate.getTermMonths());
        }
        assertEquals(java.util.Arrays.asList(0, 1, 3, 6, 12), terms);
    }

    @Test
    public void updateAll_savesOnlyChangedTermsAndAuditsEach() {
        java.util.Map<Integer, Double> table = new java.util.LinkedHashMap<>();
        table.put(0, 0.5);
        table.put(1, 3.6);
        table.put(3, 4.8);
        table.put(6, 5.2);
        table.put(12, 6.0);
        OfficerResult<List<com.example.mobilebanking.domain.model.banking.InterestRate>> result =
                updateRate.executeAll(Fakes.OFFICER, table);
        assertTrue(result.isSuccess());
        assertEquals(2, result.getValue().size());
        assertEquals(4.8, rates.find(3).getAnnualRatePercent(), 0.0);
        assertEquals(6.0, rates.find(12).getAnnualRatePercent(), 0.0);
        assertEquals(5.2, rates.find(6).getAnnualRatePercent(), 0.0);
        assertEquals(2, audit.logs.size());
        for (AuditLog log : audit.logs) {
            assertEquals(AuditAction.UPDATE_INTEREST_RATE, log.getAction());
            assertEquals("off-officer01", log.getActorUid());
        }
    }

    @Test
    public void updateAll_changesNothingWhenOneValueIsInvalid() {
        java.util.Map<Integer, Double> table = new java.util.LinkedHashMap<>();
        table.put(3, 4.8);
        table.put(6, 99.0);
        assertEquals(OfficerError.INVALID_RATE, updateRate.executeAll(Fakes.OFFICER, table).getError());
        assertEquals(4.6, rates.find(3).getAnnualRatePercent(), 0.0);
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void updateAll_withoutChangeWritesNoAuditAndNoNotification() {
        Customer customer = addEligibleCustomer();
        openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.SAVING, 50_000_000L, 6));
        int auditBefore = audit.logs.size();
        int notificationsBefore = accounts.getNotifications(customer.getUid()).size();
        OfficerResult<List<com.example.mobilebanking.domain.model.banking.InterestRate>> result =
                updateRate.executeAll(Fakes.OFFICER, java.util.Collections.singletonMap(6, 5.2));
        assertTrue(result.isSuccess());
        assertTrue(result.getValue().isEmpty());
        assertEquals(auditBefore, audit.logs.size());
        assertEquals(notificationsBefore, accounts.getNotifications(customer.getUid()).size());
    }

    @Test
    public void updateAll_notifiesOnlyCustomersWithSavingAndKeepsTheirLockedRate() {
        Customer saver = addEligibleCustomer();
        Customer checkingOnly = Fakes.customer("cus-checking", "0922222222", "079305007777", CustomerStatus.ACTIVE,
                KycStatus.ENROLLED);
        customers.list.add(checkingOnly);
        Account saving = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(saver.getUid(), AccountType.SAVING, 50_000_000L, 6)).getValue();
        openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(checkingOnly.getUid(), AccountType.CHECKING, 0, 0));
        int before = accounts.getNotifications(saver.getUid()).size();

        java.util.Map<Integer, Double> table = new java.util.LinkedHashMap<>();
        table.put(6, 5.5);
        table.put(12, 6.0);
        assertTrue(updateRate.executeAll(Fakes.OFFICER, table).isSuccess());

        List<Notification> notifications = accounts.getNotifications(saver.getUid());
        assertEquals(before + 1, notifications.size());
        Notification rateChanged = null;
        for (Notification notification : notifications) {
            if (notification.getType() == Notification.Type.RATE_CHANGED) {
                rateChanged = notification;
            }
        }
        assertNotNull(rateChanged);
        assertTrue(rateChanged.getBody().contains("6 tháng: 5,2 → 5,5%/năm"));
        assertTrue(rateChanged.getBody().contains("12 tháng: 5,8 → 6%/năm"));
        for (Notification notification : accounts.getNotifications(checkingOnly.getUid())) {
            assertFalse(notification.getType() == Notification.Type.RATE_CHANGED);
        }
        // Sổ đang gửi giữ lãi suất đã chốt; sổ mở sau khi lưu dùng lãi suất mới
        assertEquals(5.2, accounts.findAccountNow(saving.getNumber()).getAnnualRatePercent(), 0.0);
        Account later = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(saver.getUid(), AccountType.SAVING, 50_000_000L, 6)).getValue();
        assertEquals(5.5, later.getAnnualRatePercent(), 0.0);
    }

    @Test
    public void updateAll_refusesNonOfficer() {
        assertEquals(OfficerError.FORBIDDEN,
                updateRate.executeAll(Fakes.CUSTOMER_USER, java.util.Collections.singletonMap(6, 5.0)).getError());
    }

    @Test
    public void openSaving_refusesNoTermRate() {
        Customer customer = addEligibleCustomer();
        assertEquals(OfficerError.RATE_NOT_FOUND, openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.SAVING, 50_000_000L, 0)).getError());
    }

    // ---- Nạp tiền ban đầu và giải ngân qua TransactionService ----

    @Test
    public void openChecking_recordsInitialDepositTransactionNotificationAndAudit() {
        Customer customer = addEligibleCustomer();
        Account account = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.CHECKING, 2_000_000L, 0)).getValue();
        assertEquals(2_000_000L, accounts.findAccountNow(account.getNumber()).getBalance());

        List<Transaction> history = historyOf(account.getNumber());
        assertEquals(1, history.size());
        Transaction deposit = history.get(0);
        assertEquals(Transaction.Type.DEPOSIT, deposit.getType());
        assertEquals(Transaction.Direction.IN, deposit.getDirection());
        assertEquals(Transaction.Status.SUCCESS, deposit.getStatus());
        assertEquals("Nạp tiền ban đầu tại quầy", deposit.getDescription());
        assertEquals(2_000_000L, deposit.getAmount());
        assertEquals(Long.valueOf(2_000_000L), deposit.getToBalanceAfter());
        assertNull(deposit.getFromBalanceAfter());
        assertEquals(AuthMethod.OFFICER, deposit.getAuthMethod());
        assertNotNull(deposit.getRefCode());

        List<Notification> notifications = accounts.getNotifications(customer.getUid());
        assertEquals(1, notifications.size());
        assertEquals(Notification.Type.DEPOSIT_RECEIVED, notifications.get(0).getType());
        assertEquals("account/" + account.getNumber(), notifications.get(0).getDeepLink());
        assertFalse(notifications.get(0).isRead());

        AuditLog log = auditOf(AuditAction.DEPOSIT);
        assertEquals(account.getNumber(), log.getTargetId());
        assertEquals("0", log.getBefore().get("balance"));
        assertEquals("2000000", log.getAfter().get("balance"));
        assertEquals(deposit.getRefCode(), log.getAfter().get("refCode"));
    }

    @Test
    public void openChecking_withZeroAmountWritesNoDeposit() {
        Customer customer = addEligibleCustomer();
        Account account = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.CHECKING, 0, 0)).getValue();
        assertEquals(0L, accounts.findAccountNow(account.getNumber()).getBalance());
        assertTrue(accounts.getTransactions().isEmpty());
        assertTrue(accounts.getNotifications(customer.getUid()).isEmpty());
    }

    @Test
    public void openSaving_principalComesFromDepositTransaction() {
        Customer customer = addEligibleCustomer();
        Account account = openAccount.execute(Fakes.OFFICER,
                new OpenAccountUseCase.Request(customer.getUid(), AccountType.SAVING, 50_000_000L, 6)).getValue();
        assertEquals(50_000_000L, account.getBalance());
        Transaction deposit = historyOf(account.getNumber()).get(0);
        assertEquals(Transaction.Type.DEPOSIT, deposit.getType());
        assertEquals(Long.valueOf(50_000_000L), deposit.getToBalanceAfter());
    }

    @Test
    public void createLoan_disbursesPrincipalIntoRepayAccountWithTransactionNotificationAndAudit() {
        Customer customer = addEligibleCustomer();
        String repay = addRepayAccount(customer); // nạp ban đầu 1.000.000
        CreateLoanUseCase.Result result = createLoan.execute(Fakes.OFFICER, customer.getUid(), terms(), repay)
                .getValue();
        String loanNumber = result.getAccount().getNumber();

        assertEquals(501_000_000L, accounts.findAccountNow(repay).getBalance());
        // Dư nợ vay giữ nguyên bằng số tiền vay, không bị cộng thêm
        assertEquals(500_000_000L, accounts.findAccountNow(loanNumber).getBalance());

        Transaction disbursement = result.getDisbursement();
        assertEquals(Transaction.Type.DEPOSIT, disbursement.getType());
        assertEquals(Transaction.Direction.IN, disbursement.getDirection());
        assertEquals(Transaction.Status.SUCCESS, disbursement.getStatus());
        assertEquals("Giải ngân khoản vay " + loanNumber, disbursement.getDescription());
        assertEquals(repay, disbursement.getAccountNumber());
        assertEquals(500_000_000L, disbursement.getAmount());
        assertEquals(Long.valueOf(501_000_000L), disbursement.getToBalanceAfter());
        assertNull(disbursement.getFromBalanceAfter());
        assertEquals(AuthMethod.OFFICER, disbursement.getAuthMethod());
        assertTrue(historyOf(repay).contains(disbursement));

        List<Notification> notifications = accounts.getNotifications(customer.getUid());
        assertEquals(2, notifications.size()); // nạp ban đầu và giải ngân
        assertEquals("account/" + repay, notifications.get(0).getDeepLink());

        AuditLog log = auditOf(AuditAction.DEPOSIT);
        assertEquals(repay, log.getTargetId());
        assertEquals("1000000", log.getBefore().get("balance"));
        assertEquals("501000000", log.getAfter().get("balance"));
        assertEquals(disbursement.getRefCode(), log.getAfter().get("refCode"));
    }

    @Test
    public void everyDepositGetsAUniqueRefCode() {
        Customer customer = addEligibleCustomer();
        Set<String> refCodes = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            Account account = openAccount.execute(Fakes.OFFICER,
                    new OpenAccountUseCase.Request(customer.getUid(), AccountType.CHECKING, 1_000L + i, 0)).getValue();
            assertTrue(refCodes.add(historyOf(account.getNumber()).get(0).getRefCode()));
        }
    }

    @Test
    public void deposit_sameTxnIdTwiceCreditsOnlyOnce() {
        Customer customer = addEligibleCustomer();
        String number = addRepayAccount(customer); // số dư 1.000.000 sau nạp ban đầu
        int transactionsBefore = accounts.getTransactions().size();
        int notificationsBefore = accounts.getNotifications(customer.getUid()).size();

        Transaction first = transactionService.deposit("txn-dup", number, 5_000_000L, "Giải ngân thử",
                AuthMethod.OFFICER);
        Transaction second = transactionService.deposit("txn-dup", number, 5_000_000L, "Giải ngân thử",
                AuthMethod.OFFICER);

        assertSame(first, second);
        assertEquals(6_000_000L, accounts.findAccountNow(number).getBalance());
        assertEquals(transactionsBefore + 1, accounts.getTransactions().size());
        assertEquals(notificationsBefore + 1, accounts.getNotifications(customer.getUid()).size());
    }

    @Test
    public void deposit_differentTxnIdsEachCredit() {
        Customer customer = addEligibleCustomer();
        String number = addRepayAccount(customer);
        transactionService.deposit("txn-a", number, 1_000L, "a", AuthMethod.OFFICER);
        transactionService.deposit("txn-b", number, 2_000L, "b", AuthMethod.OFFICER);
        assertEquals(1_003_000L, accounts.findAccountNow(number).getBalance());
    }

    @Test
    public void deposit_rejectsNonPositiveAmountAndUnusableAccountWithoutChangingAnything() {
        Customer customer = addEligibleCustomer();
        String number = addRepayAccount(customer);
        int transactionsBefore = accounts.getTransactions().size();
        try {
            transactionService.deposit("txn-zero", number, 0, "x", AuthMethod.OFFICER);
            org.junit.Assert.fail("Số tiền 0 phải bị từ chối");
        } catch (IllegalArgumentException expected) {
            // đúng
        }
        try {
            transactionService.deposit("txn-missing", "9999999999", 1_000L, "x", AuthMethod.OFFICER);
            org.junit.Assert.fail("Tài khoản không tồn tại phải bị từ chối");
        } catch (IllegalStateException expected) {
            // đúng
        }
        assertEquals(1_000_000L, accounts.findAccountNow(number).getBalance());
        assertEquals(transactionsBefore, accounts.getTransactions().size());
    }
}
