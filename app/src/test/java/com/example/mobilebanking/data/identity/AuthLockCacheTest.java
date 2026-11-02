package com.example.mobilebanking.data.identity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.rules.identity.LockoutPolicy;

import org.junit.Test;

import java.time.Instant;

/** Kết quả đọc server về muộn không được ghi đè bộ đếm sai máy vừa ghi; unlockedAt luôn được ghi nhận. */
public class AuthLockCacheTest {

    private static final String UID = "u1";
    private static final Instant T0 = Instant.parse("2026-10-26T03:00:00Z");

    private static LockoutPolicy.State count(int failed) {
        return new LockoutPolicy.State(failed, null);
    }

    @Test
    public void staleReadIssuedBeforeAWrite_isDroppedSoTheCounterKeepsGrowing() {
        AuthLockCache cache = new AuthLockCache();
        for (int attempt = 1; attempt <= 3; attempt++) {
            long ticket = cache.beginRead(UID);                 // read() gửi lệnh đọc rồi trả bộ đếm đệm
            cache.beginWrite(UID, count(attempt));              // recordFailure ghi lần sai mới
            assertFalse(cache.applyRead(UID, ticket, count(attempt - 1), null)); // server trả giá trị trước lần ghi
            cache.endWrite(UID);
            assertEquals(attempt, cache.get(UID).getFailedCount());
        }
    }

    @Test
    public void readWhileAWriteIsStillInFlight_isDropped() {
        AuthLockCache cache = new AuthLockCache();
        cache.beginWrite(UID, count(2));
        long ticket = cache.beginRead(UID);

        assertFalse(cache.applyRead(UID, ticket, count(1), null));
        assertEquals(2, cache.get(UID).getFailedCount());
    }

    @Test
    public void readAfterTheWriteSettled_isAcceptedAndBecomesTheConfirmedServerState() {
        AuthLockCache cache = new AuthLockCache();
        assertNull(cache.get(UID));
        cache.beginWrite(UID, new LockoutPolicy.State(3, null));
        cache.endWrite(UID);

        long ticket = cache.beginRead(UID);
        assertTrue(cache.applyRead(UID, ticket, LockoutPolicy.State.none(), null));
        assertEquals(0, cache.get(UID).getFailedCount());
        assertEquals(0, cache.confirmed(UID).getFailedCount());
    }

    @Test
    public void unlockedAt_isRecordedEvenWhenTheReadIsStale_andOnlyMovesForward() {
        AuthLockCache cache = new AuthLockCache();
        cache.beginWrite(UID, count(1));
        long stale = cache.beginRead(UID);
        cache.beginWrite(UID, count(2));

        assertFalse(cache.applyRead(UID, stale, count(0), T0.plusSeconds(60)));
        assertEquals(T0.plusSeconds(60), cache.getUnlockedAt(UID));

        cache.applyRead(UID, cache.beginRead(UID), count(0), T0.plusSeconds(10));   // cũ hơn: không lùi
        assertEquals(T0.plusSeconds(60), cache.getUnlockedAt(UID));
    }
}
