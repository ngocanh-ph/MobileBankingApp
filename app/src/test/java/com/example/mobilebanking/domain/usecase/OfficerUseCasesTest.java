package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.AuditLog;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.CustomerStatus;
import com.example.mobilebanking.domain.model.Installment;
import com.example.mobilebanking.domain.model.KycStatus;
import com.example.mobilebanking.domain.model.LoanTerms;
import com.example.mobilebanking.domain.model.RepaymentFrequency;
import com.example.mobilebanking.domain.model.RepaymentMethod;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.rules.AuthValidator;

import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Random;

public class OfficerUseCasesTest {

    private static final String CUSTOMER_UID = "cus-0901234567";

    private Fakes.FakeCustomers customers;
    private Fakes.FakeAccounts accounts;
    private Fakes.FakeRates rates;
    private Fakes.FakeAudit audit;

    private CreateCustomerUseCase createCustomer;
    private OpenAccountUseCase openAccount;
    private CreateLoanUseCase createLoan;
    private UpdateInterestRateUseCase updateRate;

    @Before
    public void setUp() {
        customers = new Fakes.FakeCustomers();
        accounts = new Fakes.FakeAccounts();
        rates = new Fakes.FakeRates();
        audit = new Fakes.FakeAudit();
        Random random = new Random(11);
        createCustomer = new CreateCustomerUseCase(customers, audit, Fakes.CLOCK, random);
        openAccount = new OpenAccountUseCase(accounts, customers, rates, audit, Fakes.CLOCK, random);
        createLoan = new CreateLoanUseCase(accounts, customers, audit, Fakes.CLOCK, random);
        updateRate = new UpdateInterestRateUseCase(rates, audit, Fakes.CLOCK);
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
        assertTrue(accounts.accounts.isEmpty());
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

        AuditLog log = audit.logs.get(0);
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
        assertEquals("5.2", audit.logs.get(0).getAfter().get("annualRatePercent"));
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
        assertTrue(accounts.accounts.isEmpty());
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
        assertEquals(300, accounts.accounts.size());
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

        AuditLog log = audit.logs.get(0);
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
        OfficerResult<com.example.mobilebanking.domain.model.InterestRate> result =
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
}
