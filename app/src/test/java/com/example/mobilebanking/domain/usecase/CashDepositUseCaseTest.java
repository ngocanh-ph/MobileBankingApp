package com.example.mobilebanking.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.service.transaction.TransactionService;
import com.example.mobilebanking.domain.usecase.transaction.CashDepositUseCase;

import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;

public class CashDepositUseCaseTest {

    private static final String OWNER = "cus-0901234567";
    private static final String CHECKING = "1000000001";

    private Fakes.FakeAccounts accounts;
    private Fakes.FakeAudit audit;
    private CashDepositUseCase useCase;

    @Before
    public void setUp() {
        accounts = new Fakes.FakeAccounts();
        accounts.saveAccount(Account.checking(CHECKING, OWNER, "Thanh toán", 1_000_000L));
        audit = new Fakes.FakeAudit();
        TransactionService service = new TransactionService(accounts, Fakes.CLOCK,
                new TransferLimitRule(Policy.simulatedDefault()));
        useCase = new CashDepositUseCase(accounts, service, audit, Fakes.CLOCK);
    }

    @Test
    public void officerDepositsCash_balanceAuditAndTransactionRecorded() {
        CashDepositUseCase.Result result = useCase.execute(Fakes.OFFICER, "cash-1", CHECKING, 2_000_000L);
        assertTrue(result.isSuccess());
        assertEquals(3_000_000L, accounts.findAccountNow(CHECKING).getBalance());
        assertEquals(3_000_000L, result.getAccount().getBalance());
        assertEquals(AuthMethod.OFFICER, result.getTransaction().getAuthMethod());
        assertEquals(CashDepositUseCase.DESCRIPTION, result.getTransaction().getDescription());
        AuditLog log = audit.logs.get(0);
        assertEquals(AuditAction.DEPOSIT, log.getAction());
        assertEquals("1000000", log.getBefore().get("balance"));
        assertEquals("3000000", log.getAfter().get("balance"));
    }

    @Test
    public void noLimitOnCashDeposit_largeAmountAccepted() {
        assertTrue(useCase.execute(Fakes.OFFICER, "cash-big", CHECKING, 900_000_000L).isSuccess());
        assertEquals(901_000_000L, accounts.findAccountNow(CHECKING).getBalance());
    }

    @Test
    public void sameTxnIdSubmittedTwice_creditsOnlyOnce() {
        useCase.execute(Fakes.OFFICER, "cash-dup", CHECKING, 500_000L);
        useCase.execute(Fakes.OFFICER, "cash-dup", CHECKING, 500_000L);
        assertEquals(1_500_000L, accounts.findAccountNow(CHECKING).getBalance());
    }

    @Test
    public void rejectsBadInput() {
        assertEquals(CashDepositUseCase.Error.FORBIDDEN,
                useCase.execute(Fakes.CUSTOMER_USER, "c1", CHECKING, 1_000L).getError());
        assertEquals(CashDepositUseCase.Error.INVALID_AMOUNT, useCase.execute(Fakes.OFFICER, "c2", CHECKING, 0).getError());
        assertEquals(CashDepositUseCase.Error.INVALID_AMOUNT, useCase.execute(Fakes.OFFICER, "c3", CHECKING, -5).getError());
        assertEquals(CashDepositUseCase.Error.AMOUNT_TOO_LARGE,
                useCase.execute(Fakes.OFFICER, "c4", CHECKING, CashDepositUseCase.SANITY_MAX_AMOUNT + 1).getError());
        assertEquals(CashDepositUseCase.Error.ACCOUNT_NOT_FOUND,
                useCase.execute(Fakes.OFFICER, "c5", "9999999999", 1_000L).getError());
        assertEquals(1_000_000L, accounts.findAccountNow(CHECKING).getBalance());
        assertTrue(audit.logs.isEmpty());
    }

    @Test
    public void onlyActiveCheckingAccountsReceiveCash() {
        accounts.saveAccount(Account.saving("2000000001", OWNER, "Tiết kiệm", 1_000_000L, 5.5, 12,
                LocalDate.of(2027, 11, 6)));
        assertEquals(CashDepositUseCase.Error.WRONG_TYPE,
                useCase.execute(Fakes.OFFICER, "c6", "2000000001", 1_000L).getError());
        accounts.saveAccount(accounts.findAccountNow(CHECKING).withStatus(AccountStatus.FROZEN));
        assertEquals(CashDepositUseCase.Error.ACCOUNT_NOT_ACTIVE,
                useCase.execute(Fakes.OFFICER, "c7", CHECKING, 1_000L).getError());
        accounts.saveAccount(accounts.findAccountNow(CHECKING).withStatus(AccountStatus.CLOSED));
        assertEquals(CashDepositUseCase.Error.ACCOUNT_NOT_ACTIVE,
                useCase.execute(Fakes.OFFICER, "c8", CHECKING, 1_000L).getError());
    }
}
