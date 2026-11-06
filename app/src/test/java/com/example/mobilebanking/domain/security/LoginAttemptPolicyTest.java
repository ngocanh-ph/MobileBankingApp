package com.example.mobilebanking.domain.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

public class LoginAttemptPolicyTest {

    private static final String PHONE = "0901234567";

    private static final class MemoryStore implements LoginAttemptPolicy.Store {
        final Map<String, LoginAttemptPolicy.State> map = new HashMap<>();

        @Override
        public LoginAttemptPolicy.State load(String key) {
            LoginAttemptPolicy.State s = map.get(key);
            return s == null ? new LoginAttemptPolicy.State(0, 0) : s;
        }

        @Override
        public void save(String key, LoginAttemptPolicy.State state) {
            map.put(key, state);
        }

        @Override
        public void clear(String key) {
            map.remove(key);
        }
    }

    private static final class MutableClock extends Clock {
        long now = 1_000_000L;

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(now);
        }
    }

    private MemoryStore store;
    private MutableClock clock;
    private LoginAttemptPolicy policy;

    @Before
    public void setUp() {
        store = new MemoryStore();
        clock = new MutableClock();
        policy = new LoginAttemptPolicy(store, clock);
    }

    @Test
    public void eachWrongAttemptReportsRemaining_fifthLocks() {
        assertEquals(4, policy.recordFailure(PHONE));
        assertEquals(3, policy.recordFailure(PHONE));
        assertEquals(2, policy.recordFailure(PHONE));
        assertEquals(1, policy.recordFailure(PHONE));
        assertEquals(0, policy.lockedRemainingMillis(PHONE));
        assertEquals(0, policy.recordFailure(PHONE));
        assertEquals(LoginAttemptPolicy.LOCK_MILLIS, policy.lockedRemainingMillis(PHONE));
    }

    @Test
    public void lockExpires_thenCountingRestartsFromFullAllowance() {
        for (int i = 0; i < LoginAttemptPolicy.MAX_ATTEMPTS; i++) {
            policy.recordFailure(PHONE);
        }
        clock.now += LoginAttemptPolicy.LOCK_MILLIS - 1;
        assertTrue(policy.lockedRemainingMillis(PHONE) > 0);
        clock.now += 1;
        assertEquals(0, policy.lockedRemainingMillis(PHONE));
        assertEquals(LoginAttemptPolicy.MAX_ATTEMPTS - 1, policy.recordFailure(PHONE));
    }

    @Test
    public void successfulLoginResetsTheCounter_andPhonesAreIndependent() {
        policy.recordFailure(PHONE);
        policy.recordFailure(PHONE);
        policy.recordSuccess(PHONE);
        assertEquals(LoginAttemptPolicy.MAX_ATTEMPTS - 1, policy.recordFailure(PHONE));
        assertEquals(LoginAttemptPolicy.MAX_ATTEMPTS - 1, policy.recordFailure("0912345678"));
    }
}
