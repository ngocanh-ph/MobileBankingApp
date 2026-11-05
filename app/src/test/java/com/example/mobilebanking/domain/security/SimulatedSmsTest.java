package com.example.mobilebanking.domain.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

public class SimulatedSmsTest {

    /** Đồng hồ có thể chỉnh để thử hết hạn. */
    private static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-11-05T03:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MutableClock clock = new MutableClock();
    private final SimulatedSms sms = new SimulatedSms(clock, new SecureRandom());

    @Test
    public void codeIsSixDigits_andAcceptedOnce() {
        String code = sms.issue("u1");
        assertEquals(6, code.length());
        assertTrue(code.matches("[0-9]{6}"));
        assertEquals(SimulatedSms.Result.OK, sms.verify("u1", code));
        assertEquals(SimulatedSms.Result.NO_CODE, sms.verify("u1", code));
    }

    @Test
    public void wrongCodes_lockAfterMaxAttempts_evenTheRightOneThenFails() {
        String code = sms.issue("u1");
        String wrong = code.equals("000000") ? "111111" : "000000";
        assertEquals(SimulatedSms.Result.WRONG, sms.verify("u1", wrong));
        assertEquals(SimulatedSms.MAX_ATTEMPTS - 1, sms.remainingAttempts("u1"));
        assertEquals(SimulatedSms.Result.WRONG, sms.verify("u1", wrong));
        assertEquals(SimulatedSms.Result.LOCKED, sms.verify("u1", wrong));
        assertEquals(SimulatedSms.Result.LOCKED, sms.verify("u1", code));
    }

    @Test
    public void expiredCode_isRejected_andNewIssueWorks() {
        String code = sms.issue("u1");
        clock.now = clock.now.plusSeconds(SimulatedSms.VALIDITY_SECONDS);
        assertEquals(SimulatedSms.Result.EXPIRED, sms.verify("u1", code));
        String fresh = sms.issue("u1");
        assertEquals(SimulatedSms.Result.OK, sms.verify("u1", fresh));
    }

    @Test
    public void codesArePerUser() {
        String a = sms.issue("u1");
        assertEquals(SimulatedSms.Result.NO_CODE, sms.verify("u2", a));
        assertEquals(SimulatedSms.Result.OK, sms.verify("u1", a));
    }
}
