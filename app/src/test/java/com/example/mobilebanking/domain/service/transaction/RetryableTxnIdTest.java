package com.example.mobilebanking.domain.service.transaction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import com.example.mobilebanking.domain.model.transaction.TransferFailure;

import org.junit.Test;

public class RetryableTxnIdTest {

    @Test
    public void unavailableKeepsTheIdForTheNextAttemptOnly() {
        RetryableTxnId ids = new RetryableTxnId();
        String first = ids.beginAttempt();
        ids.record(TransferFailure.UNAVAILABLE);
        assertEquals(first, ids.beginAttempt());
        ids.record(TransferFailure.UNAVAILABLE);
        assertEquals(first, ids.beginAttempt());

        ids.record(null);
        assertNotEquals(first, ids.beginAttempt());
    }

    @Test
    public void everyOtherOutcomeStartsAFreshTransaction() {
        for (TransferFailure failure : TransferFailure.values()) {
            if (failure == TransferFailure.UNAVAILABLE) {
                continue;
            }
            RetryableTxnId ids = new RetryableTxnId();
            String before = ids.beginAttempt();
            ids.record(failure);
            assertNotEquals("Sau " + failure + " phải sinh txnId mới", before, ids.beginAttempt());
        }
    }

    @Test
    public void currentIsStableUntilANewAttemptBegins() {
        RetryableTxnId ids = new RetryableTxnId();
        String id = ids.current();
        assertEquals(id, ids.current());
        ids.record(null);
        assertEquals(id, ids.current());
    }
}
