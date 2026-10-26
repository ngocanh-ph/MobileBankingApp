package com.example.mobilebanking.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.rules.LockoutPolicy;

import org.junit.Test;

/** Kết quả đọc server về muộn không được ghi đè bộ đếm sai máy vừa ghi (nguyên nhân PIN sai không bao giờ bị khóa). */
public class AuthLockCacheTest {

    private static final String UID = "u1";

    private static LockoutPolicy.State count(int failed) {
        return new LockoutPolicy.State(failed, null);
    }

    @Test
    public void staleReadIssuedBeforeAWrite_isDroppedSoTheCounterKeepsGrowing() {
        AuthLockCache cache = new AuthLockCache();
        for (int attempt = 1; attempt <= 3; attempt++) {
            long ticket = cache.beginRead(UID);                 // read() gửi lệnh đọc rồi trả bộ đếm đệm
            cache.beginWrite(UID, count(attempt));              // recordFailure ghi lần sai mới
            assertFalse(cache.applyRead(UID, ticket, count(attempt - 1))); // server trả giá trị trước lần ghi
            cache.endWrite(UID, true);
            assertEquals(attempt, cache.get(UID).getFailedCount());
        }
    }

    @Test
    public void readWhileAWriteIsStillInFlight_isDropped() {
        AuthLockCache cache = new AuthLockCache();
        cache.beginWrite(UID, count(2));
        long ticket = cache.beginRead(UID);

        assertFalse(cache.applyRead(UID, ticket, count(1)));
        assertEquals(2, cache.get(UID).getFailedCount());
    }

    @Test
    public void readAfterTheWriteSettled_isAcceptedSoOfficerUnlockTakesEffect() {
        AuthLockCache cache = new AuthLockCache();
        assertNull(cache.get(UID));
        cache.beginWrite(UID, new LockoutPolicy.State(3, null));
        cache.endWrite(UID, true);

        long ticket = cache.beginRead(UID);
        assertTrue(cache.applyRead(UID, ticket, LockoutPolicy.State.none()));
        assertEquals(0, cache.get(UID).getFailedCount());
    }

    @Test
    public void afterAFailedWrite_aLowerServerReadCannotEraseTheLocalCounter() {
        AuthLockCache cache = new AuthLockCache();
        cache.beginWrite(UID, count(5));
        cache.endWrite(UID, false);                              // Rules từ chối: server vẫn là 0

        long ticket = cache.beginRead(UID);
        assertFalse(cache.applyRead(UID, ticket, count(0)));
        assertEquals(5, cache.get(UID).getFailedCount());
        assertTrue(cache.isDiverged(UID));
    }

    @Test
    public void onceTheServerCatchesUpOrAWriteSucceeds_theServerIsTrustedAgain() {
        AuthLockCache cache = new AuthLockCache();
        cache.beginWrite(UID, count(5));
        cache.endWrite(UID, false);

        long ticket = cache.beginRead(UID);
        assertTrue(cache.applyRead(UID, ticket, count(5)));
        assertFalse(cache.isDiverged(UID));

        cache.beginWrite(UID, count(0));
        cache.endWrite(UID, true);
        ticket = cache.beginRead(UID);
        assertTrue(cache.applyRead(UID, ticket, count(0)));
    }
}
