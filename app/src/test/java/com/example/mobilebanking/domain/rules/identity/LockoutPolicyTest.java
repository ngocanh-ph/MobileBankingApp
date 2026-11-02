package com.example.mobilebanking.domain.rules.identity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Duration;
import java.time.Instant;

public class LockoutPolicyTest {

    private static final Instant T0 = Instant.parse("2026-10-26T03:00:00Z");
    private final LockoutPolicy policy = new LockoutPolicy(5, 15);

    private LockoutPolicy.State failTimes(LockoutPolicy.State from, int times, Instant now) {
        LockoutPolicy.State state = from;
        for (int i = 0; i < times; i++) {
            state = policy.onFailure(state, now).getState();
        }
        return state;
    }

    @Test
    public void freshStateIsNotLockedAndHasAllAttempts() {
        LockoutPolicy.State state = LockoutPolicy.State.none();
        assertFalse(policy.isLocked(state, T0));
        assertEquals(5, policy.attemptsLeft(state));
        assertEquals(Duration.ZERO, policy.remaining(state, T0));
    }

    @Test
    public void countsFailuresAndLocksOnTheFifth() {
        LockoutPolicy.State state = LockoutPolicy.State.none();
        for (int i = 1; i <= 4; i++) {
            LockoutPolicy.Failure failure = policy.onFailure(state, T0);
            state = failure.getState();
            assertTrue(failure.isCounted());
            assertFalse(failure.isTemporarilyLocked());
            assertEquals(i, state.getFailedCount());
            assertEquals(5 - i, policy.attemptsLeft(state));
            assertFalse(policy.isLocked(state, T0));
        }
        LockoutPolicy.Failure fifth = policy.onFailure(state, T0);
        assertTrue(fifth.isTemporarilyLocked());
        assertFalse(fifth.isAccountLocked());
        assertEquals(5, fifth.getState().getFailedCount());
        assertEquals(T0.plus(Duration.ofMinutes(15)), fifth.getState().getLockedUntil());
        assertTrue(policy.isLocked(fifth.getState(), T0));
        assertEquals(Duration.ofMinutes(15), policy.remaining(fifth.getState(), T0));
    }

    @Test
    public void remainingShrinksAsTimePasses() {
        LockoutPolicy.State locked = failTimes(LockoutPolicy.State.none(), 5, T0);
        assertEquals(Duration.ofMinutes(10), policy.remaining(locked, T0.plus(Duration.ofMinutes(5))));
        assertEquals(Duration.ofSeconds(1), policy.remaining(locked, T0.plus(Duration.ofMinutes(15))
                .minusSeconds(1)));
    }

    @Test
    public void attemptsWhileLockedAreIgnoredAndDoNotExtendTheLock() {
        LockoutPolicy.State locked = failTimes(LockoutPolicy.State.none(), 5, T0);
        Instant later = T0.plus(Duration.ofMinutes(3));
        LockoutPolicy.Failure ignored = policy.onFailure(locked, later);
        assertFalse(ignored.isCounted());
        assertFalse(ignored.isTemporarilyLocked());
        assertEquals(locked, ignored.getState());
    }

    @Test
    public void lockExpiresExactlyAtLockedUntil() {
        LockoutPolicy.State locked = failTimes(LockoutPolicy.State.none(), 5, T0);
        Instant until = locked.getLockedUntil();
        assertTrue(policy.isLocked(locked, until.minusMillis(1)));
        assertFalse(policy.isLocked(locked, until));
        assertFalse(policy.isLocked(locked, until.plusSeconds(1)));
        assertEquals(Duration.ZERO, policy.remaining(locked, until));
    }

    @Test
    public void afterExpiryTheCountContinuesAndTheNextLockComesAtTen() {
        LockoutPolicy.State locked = failTimes(LockoutPolicy.State.none(), 5, T0);
        Instant after = locked.getLockedUntil().plusSeconds(1);
        LockoutPolicy.Failure sixth = policy.onFailure(locked, after);
        assertTrue(sixth.isCounted());
        assertFalse(sixth.isTemporarilyLocked());
        assertEquals(6, sixth.getState().getFailedCount());
        assertNull(sixth.getState().getLockedUntil());
        assertEquals(4, policy.attemptsLeft(sixth.getState()));

        LockoutPolicy.State tenth = failTimes(sixth.getState(), 4, after);
        assertEquals(10, tenth.getFailedCount());
        assertTrue(policy.isLocked(tenth, after));
    }

    @Test
    public void correctEntryResetsEverything() {
        LockoutPolicy.State state = failTimes(LockoutPolicy.State.none(), 4, T0);
        assertEquals(LockoutPolicy.State.none(), policy.onSuccess());
        // sau lần đúng lại có đủ 5 lần
        assertEquals(5, policy.attemptsLeft(policy.onSuccess()));
        assertEquals(4, state.getFailedCount());
    }

    @Test
    public void thirdTemporaryLockEscalatesToAccountLock() {
        LockoutPolicy.State state = LockoutPolicy.State.none();
        Instant now = T0;
        for (int round = 1; round <= 3; round++) {
            state = failTimes(state, 4, now);
            LockoutPolicy.Failure last = policy.onFailure(state, now);
            state = last.getState();
            assertTrue(last.isTemporarilyLocked());
            assertEquals(round == 3, last.isAccountLocked());
            now = state.getLockedUntil().plusSeconds(1); // đợi hết khóa tạm rồi sai tiếp
        }
        assertEquals(15, state.getFailedCount());
        assertTrue(policy.reachesAccountLock(state));
    }

    @Test
    public void twoTemporaryLocksDoNotLockTheAccount() {
        LockoutPolicy.State state = failTimes(LockoutPolicy.State.none(), 10, T0.plus(Duration.ofHours(1)));
        assertFalse(policy.reachesAccountLock(state));
    }

    @Test
    public void mergeKeepsTheWorseOfBothSides() {
        LockoutPolicy.State local = new LockoutPolicy.State(2, null);
        LockoutPolicy.State remote = new LockoutPolicy.State(7, T0.plusSeconds(60));
        LockoutPolicy.State merged = local.mergedWith(remote);
        assertEquals(7, merged.getFailedCount());
        assertEquals(T0.plusSeconds(60), merged.getLockedUntil());
        assertEquals(merged, remote.mergedWith(local));
        assertEquals(local, local.mergedWith(null));
        assertEquals(T0.plusSeconds(90),
                new LockoutPolicy.State(1, T0.plusSeconds(90)).mergedWith(remote).getLockedUntil());
    }

    @Test
    public void policyParametersComeFromTheOtpMaxAttemptsAndLockMinutesOfPolicy() {
        LockoutPolicy strict = new LockoutPolicy(3, 1);
        LockoutPolicy.State state = LockoutPolicy.State.none();
        for (int i = 0; i < 3; i++) {
            state = strict.onFailure(state, T0).getState();
        }
        assertEquals(T0.plus(Duration.ofMinutes(1)), state.getLockedUntil());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonsensePolicy() {
        new LockoutPolicy(0, 15);
    }

    @Test
    public void invalidPolicyValues_fallBackToTheDefaultFiveAttemptsAndFifteenMinutes() {
        int[][] bad = {{0, 15}, {-1, 15}, {1_000_000, 15}, {11, 15}, {5, 0}, {5, 100_000}, {0, 0}};
        for (int[] values : bad) {
            LockoutPolicy policy = LockoutPolicy.fromPolicyValues(values[0], values[1]);
            boolean attemptsBad = values[0] < 1 || values[0] > LockoutPolicy.MAX_SANE_ATTEMPTS;
            boolean minutesBad = values[1] < 1 || values[1] > LockoutPolicy.MAX_SANE_LOCK_MINUTES;
            assertEquals(attemptsBad ? 5 : values[0], policy.getMaxAttempts());
            assertEquals(minutesBad ? 15 : values[1], policy.getLockMinutes());
            assertTrue(policy.getSource().startsWith(LockoutPolicy.SOURCE_DEFAULT));
        }
    }

    @Test
    public void validPolicyValues_areUsedAndReportedAsFromPolicy() {
        LockoutPolicy policy = LockoutPolicy.fromPolicyValues(3, 1);
        assertEquals(3, policy.getMaxAttempts());
        assertEquals(1, policy.getLockMinutes());
        assertEquals(LockoutPolicy.SOURCE_POLICY, policy.getSource());
    }
}
