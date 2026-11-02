package com.example.mobilebanking.testing;

import com.example.mobilebanking.data.firebase.DocRunner;
import com.example.mobilebanking.data.firebase.DocStore;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.data.banking.FirestoreTransferLedger;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.model.banking.Recipient;
import com.example.mobilebanking.domain.model.identity.Role;
import com.example.mobilebanking.domain.model.banking.TransferFailure;
import com.example.mobilebanking.domain.model.banking.TransferRequest;
import com.example.mobilebanking.domain.model.banking.TransferResult;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.banking.LedgerUnavailableException;
import com.example.mobilebanking.domain.rules.banking.TransferLimitRule;
import com.example.mobilebanking.domain.rules.banking.RetryableTxnId;
import com.example.mobilebanking.domain.usecase.banking.TransactionService;
import com.example.mobilebanking.domain.usecase.banking.TransferUseCase;

import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * "Thử lại" sau mất mạng/hết thời gian chờ phải gửi lại ĐÚNG txnId của lần trước: nếu lần trước thực ra đã được commit
 * thì lần này trả kết quả cũ, không trừ tiền hai lần; nếu chưa thì giao dịch chạy đúng một lần.
 */
public class RetryAfterUnavailableTest {

    private static final Instant NOW = Instant.parse("2026-10-14T03:00:00Z");
    private static final String FROM = "3344345334";
    private static final String TO = "1122334455";
    private static final Recipient INTERNAL = new Recipient("MAV", "MAV Bank", TO, "Trần Minh Khoa");
    private final Policy policy = Policy.simulatedDefault();

    /** Runner làm hỏng kết nối quanh lần commit: trước khi commit (chưa ghi gì) hoặc sau khi commit (đã ghi). */
    private static final class FlakyRunner implements DocRunner {
        final InMemoryDocRunner inner;
        boolean failBeforeCommit;
        boolean failAfterCommit;

        FlakyRunner(InMemoryDocRunner inner) {
            this.inner = inner;
        }

        @Override
        public <T> T run(Function<DocStore, T> work) {
            if (failBeforeCommit) {
                failBeforeCommit = false;
                throw new LedgerUnavailableException(new IOException("mất mạng"));
            }
            T result = inner.run(work);
            if (failAfterCommit) {
                failAfterCommit = false;
                throw new LedgerUnavailableException(new IOException("hết thời gian chờ sau khi commit"));
            }
            return result;
        }

        @Override
        public Map<String, Object> read(String path) {
            return inner.read(path);
        }

        @Override
        public List<Entry> list(String collectionPath) {
            return inner.list(collectionPath);
        }
    }

    private InMemoryDocRunner store;
    private FlakyRunner runner;
    private TransferUseCase useCase;
    private final RetryableTxnId txnIds = new RetryableTxnId();

    @Before
    public void setUp() {
        store = new InMemoryDocRunner();
        store.put("accounts/" + FROM, FirestoreMappers.accountDoc(
                Account.checking(FROM, "u1", "Thanh toán chính", 150_000_000L), NOW));
        store.put("accounts/" + TO, FirestoreMappers.accountDoc(
                Account.checking(TO, "u2", "Thanh toán chính", 8_000_000L), NOW));
        runner = new FlakyRunner(store);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        User actor = new User("u1", "Phạm Ngọc Anh", "0901234567", Role.CUSTOMER, "0012345");
        FirestoreTransferLedger ledger = new FirestoreTransferLedger(runner, clock, () -> actor, () -> "device-1");
        useCase = new TransferUseCase(ledger, new TransactionService(ledger, clock, new TransferLimitRule(policy)),
                clock, () -> false);
    }

    private TransferResult attempt() {
        TransferRequest request = new TransferRequest(txnIds.beginAttempt(), "u1", "PHAM NGOC ANH", FROM, INTERNAL,
                2_000_000L, "", true, false, false);
        TransferResult result = useCase.execute(request, policy);
        txnIds.record(result.getFailure());
        return result;
    }

    private long balance(String number) {
        return FirestoreMappers.account(number, store.doc("accounts/" + number)).getBalance();
    }

    @Test
    public void timeoutAfterCommit_retryWithSameTxnIdReturnsOldResultAndChargesOnce() {
        runner.failAfterCommit = true;
        TransferResult first = attempt();
        String firstId = first.getTxnId();
        assertEquals(TransferFailure.UNAVAILABLE, first.getFailure());
        assertEquals(148_000_000L, balance(FROM)); // thực tế lần đầu ĐÃ được ghi

        TransferResult retry = attempt();

        assertEquals("Thử lại phải dùng đúng txnId cũ", firstId, retry.getTxnId());
        assertTrue(retry.isSuccess());
        assertEquals(148_000_000L, balance(FROM));
        assertEquals(10_000_000L, balance(TO));
        assertEquals(1, store.count("transactions/"));
    }

    @Test
    public void lostConnectionBeforeCommit_retryWithSameTxnIdMovesMoneyExactlyOnce() {
        runner.failBeforeCommit = true;
        TransferResult first = attempt();
        assertEquals(TransferFailure.UNAVAILABLE, first.getFailure());
        assertEquals(150_000_000L, balance(FROM));
        assertEquals(0, store.count("transactions/"));

        TransferResult retry = attempt();

        assertEquals(first.getTxnId(), retry.getTxnId());
        assertTrue(retry.isSuccess());
        assertEquals(148_000_000L, balance(FROM));
        assertEquals(1, store.count("transactions/"));
    }

    @Test
    public void severalUnavailableAttemptsInARowKeepTheSameTxnId() {
        runner.failBeforeCommit = true;
        String id = attempt().getTxnId();
        runner.failBeforeCommit = true;
        assertEquals(id, attempt().getTxnId());
        assertEquals(id, attempt().getTxnId());
        assertEquals(148_000_000L, balance(FROM));
    }

    @Test
    public void afterSuccessTheNextTransferGetsANewTxnId() {
        String first = attempt().getTxnId();
        String second = attempt().getTxnId();
        assertNotEquals(first, second);
        assertEquals(146_000_000L, balance(FROM));
        assertEquals(2, store.count("transactions/"));
    }

    @Test
    public void afterABusinessFailureTheNextAttemptGetsANewTxnId() {
        store.put("accounts/" + FROM, FirestoreMappers.accountDoc(
                Account.checking(FROM, "u1", "Thanh toán chính", 1_000_000L), NOW));
        TransferResult failed = attempt();
        assertFalse(failed.isSuccess());
        assertEquals(TransferFailure.INSUFFICIENT_BALANCE, failed.getFailure());

        assertNotEquals(failed.getTxnId(), attempt().getTxnId());
    }
}
