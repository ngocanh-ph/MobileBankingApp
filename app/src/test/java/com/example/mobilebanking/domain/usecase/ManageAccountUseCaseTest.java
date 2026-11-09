package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.loan.LoanTerms;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.usecase.account.ManageAccountUseCase;

import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ManageAccountUseCaseTest {

    private static final String OWNER = "cus-0901234567";
    private static final String CHECKING_A = "1000000001";
    private static final String CHECKING_B = "1000000002";
    private static final String SAVING = "2000000001";
    private static final String LOAN = "3000000001";

    private Fakes.FakeAccounts accounts;
    private Fakes.FakeAudit audit;
    private List<String> alerts;
    private ManageAccountUseCase useCase;

    @Before
    public void setUp() {
        accounts = new Fakes.FakeAccounts();
        accounts.saveAccount(Account.checking(CHECKING_A, OWNER, "Thanh toán", 0));
        accounts.saveAccount(Account.checking(CHECKING_B, OWNER, "Thanh toán 2", 5_000_000L));
        audit = new Fakes.FakeAudit();
        alerts = new ArrayList<>();
        useCase = new ManageAccountUseCase(accounts, audit, Fakes.CLOCK, (userId, title, body) -> alerts.add(userId));
    }

    private static LoanTerms loanTerms() {
        return new LoanTerms(100_000_000L, 8.0, 10, RepaymentMethod.REDUCING_BALANCE, RepaymentFrequency.MONTHLY,
                LocalDate.of(2026, 11, 5));
    }

    private Account saving(long principal) {
        return Account.saving(SAVING, OWNER, "Tiết kiệm", principal, 5.5, 12, LocalDate.of(2027, 11, 6));
    }

    @Test
    public void freezeThenUnfreeze_changesStatusAndWritesAuditAndAlert() {
        ManageAccountUseCase.Result frozen = useCase.freeze(Fakes.OFFICER, CHECKING_B, "  Khách báo  mất thẻ ");
        assertTrue(frozen.isSuccess());
        assertEquals(AccountStatus.FROZEN, accounts.findAccountNow(CHECKING_B).getStatus());
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.LOCK_ACCOUNT, log.getAction());
        assertEquals(CHECKING_B, log.getAfter().get("account"));
        assertEquals("ACTIVE", log.getBefore().get("status"));
        assertEquals("FROZEN", log.getAfter().get("status"));
        assertEquals("Khách báo mất thẻ", log.getAfter().get("reason"));
        assertEquals(java.util.Collections.singletonList(OWNER), alerts);

        assertTrue(useCase.unfreeze(Fakes.OFFICER, CHECKING_B, "Đã xác minh").isSuccess());
        assertEquals(AccountStatus.ACTIVE, accounts.findAccountNow(CHECKING_B).getStatus());
        assertEquals(2, audit.logs.size());
        assertEquals(AuditAction.UNLOCK_ACCOUNT, audit.logs.get(0).getAction()); // bản ghi mới nhất đứng đầu
    }

    @Test
    public void freezeRejectsNonCheckingAndRepeatedStates() {
        accounts.saveAccount(saving(1_000_000L));
        assertEquals(ManageAccountUseCase.Error.WRONG_TYPE, useCase.freeze(Fakes.OFFICER, SAVING, "lý do").getError());
        useCase.freeze(Fakes.OFFICER, CHECKING_B, "lý do");
        assertEquals(ManageAccountUseCase.Error.ALREADY_FROZEN,
                useCase.freeze(Fakes.OFFICER, CHECKING_B, "lý do").getError());
        assertEquals(ManageAccountUseCase.Error.NOT_FROZEN,
                useCase.unfreeze(Fakes.OFFICER, CHECKING_A, "lý do").getError());
    }

    @Test
    public void customerCannotManageAccounts() {
        assertEquals(ManageAccountUseCase.Error.FORBIDDEN,
                useCase.freeze(Fakes.CUSTOMER_USER, CHECKING_B, "lý do").getError());
        assertEquals(ManageAccountUseCase.Error.FORBIDDEN,
                useCase.close(Fakes.CUSTOMER_USER, CHECKING_A, "lý do").getError());
        assertEquals(AccountStatus.ACTIVE, accounts.findAccountNow(CHECKING_B).getStatus());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void reasonIsRequiredAndBounded() {
        assertEquals(ManageAccountUseCase.Error.REASON_REQUIRED, useCase.freeze(Fakes.OFFICER, CHECKING_B, " ").getError());
        assertEquals(ManageAccountUseCase.Error.REASON_REQUIRED, useCase.close(Fakes.OFFICER, CHECKING_A, null).getError());
        String tooLong = new String(new char[ManageAccountUseCase.MAX_REASON_LENGTH + 1]).replace('\0', 'a');
        assertEquals(ManageAccountUseCase.Error.REASON_TOO_LONG,
                useCase.close(Fakes.OFFICER, CHECKING_A, tooLong).getError());
        assertEquals(AccountStatus.ACTIVE, accounts.findAccountNow(CHECKING_A).getStatus());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void closeEmptyCheckingWhenAnotherPaymentAccountRemains() {
        ManageAccountUseCase.Result result = useCase.close(Fakes.OFFICER, CHECKING_A, "Khách yêu cầu đóng");
        assertTrue(result.isSuccess());
        assertEquals(AccountStatus.CLOSED, accounts.findAccountNow(CHECKING_A).getStatus());
        assertEquals(AuditAction.CLOSE_ACCOUNT, audit.logs.get(0).getAction());
    }

    @Test
    public void closeBlockedWhileBalanceRemains() {
        assertEquals(ManageAccountUseCase.Error.HAS_BALANCE,
                useCase.close(Fakes.OFFICER, CHECKING_B, "lý do").getError());
        assertEquals(AccountStatus.ACTIVE, accounts.findAccountNow(CHECKING_B).getStatus());
    }

    @Test
    public void lastPaymentAccountCannotBeClosedButCanBeFrozen() {
        assertTrue(useCase.close(Fakes.OFFICER, CHECKING_A, "lý do").isSuccess());
        accounts.saveAccount(accounts.findAccountNow(CHECKING_B).afterWithdrawal(5_000_000L));
        assertEquals(ManageAccountUseCase.Error.SOLE_PAYMENT_ACCOUNT,
                useCase.close(Fakes.OFFICER, CHECKING_B, "lý do").getError());
        assertTrue(useCase.freeze(Fakes.OFFICER, CHECKING_B, "Khách không dùng nữa").isSuccess());
    }

    @Test
    public void paymentAccountUsedToRepayALoanCannotBeClosed() {
        accounts.saveAccount(accounts.findAccountNow(CHECKING_B).afterWithdrawal(5_000_000L));
        LoanTerms terms = loanTerms();
        accounts.saveAccount(Account.mortgage(LOAN, OWNER, "Vay thế chấp", terms, CHECKING_A,
                LocalDate.of(2026, 12, 5), 9_000_000L));
        assertEquals(ManageAccountUseCase.Error.USED_FOR_LOAN_REPAYMENT,
                useCase.close(Fakes.OFFICER, CHECKING_A, "lý do").getError());
    }

    @Test
    public void savingAndLoanClosableOnlyWhenNothingLeft() {
        accounts.saveAccount(saving(1_000_000L));
        assertEquals(ManageAccountUseCase.Error.HAS_BALANCE, useCase.close(Fakes.OFFICER, SAVING, "lý do").getError());
        accounts.saveAccount(saving(0L));
        assertTrue(useCase.close(Fakes.OFFICER, SAVING, "Sổ đã tất toán").isSuccess());

        LoanTerms terms = loanTerms();
        accounts.saveAccount(Account.mortgage(LOAN, OWNER, "Vay thế chấp", terms, CHECKING_B,
                LocalDate.of(2026, 12, 5), 9_000_000L));
        assertEquals(ManageAccountUseCase.Error.HAS_DEBT, useCase.close(Fakes.OFFICER, LOAN, "lý do").getError());
    }

    @Test
    public void closedAccountCannotBeClosedOrFrozenAgain() {
        useCase.close(Fakes.OFFICER, CHECKING_A, "lý do");
        assertEquals(ManageAccountUseCase.Error.ALREADY_CLOSED, useCase.close(Fakes.OFFICER, CHECKING_A, "lý do").getError());
        assertEquals(ManageAccountUseCase.Error.ALREADY_CLOSED, useCase.freeze(Fakes.OFFICER, CHECKING_A, "lý do").getError());
        assertEquals(ManageAccountUseCase.Error.ALREADY_CLOSED, useCase.unfreeze(Fakes.OFFICER, CHECKING_A, "lý do").getError());
    }

    @Test
    public void unknownAccountIsNotFound() {
        assertEquals(ManageAccountUseCase.Error.NOT_FOUND, useCase.freeze(Fakes.OFFICER, "9999999999", "lý do").getError());
        assertNull(accounts.findAccountNow("9999999999"));
    }
}
