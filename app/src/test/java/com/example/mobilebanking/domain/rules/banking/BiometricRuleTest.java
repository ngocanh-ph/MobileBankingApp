package com.example.mobilebanking.domain.rules.banking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.domain.model.banking.Policy;

import org.junit.Test;

import java.util.EnumSet;

public class BiometricRuleTest {

    private final BiometricRule rule = new BiometricRule(Policy.simulatedDefault());

    @Test
    public void thresholdsComeFromPolicy() {
        assertEquals(10_000_000L, rule.getPerTxnThreshold());
        assertEquals(20_000_000L, rule.getDailyThreshold());
    }

    @Test
    public void perTransaction_exactlyTenMillionDoesNotRequire() {
        assertFalse(rule.requiresBiometric(10_000_000L, 0, false));
    }

    @Test
    public void perTransaction_oneOverTenMillionRequires() {
        assertTrue(rule.requiresBiometric(10_000_001L, 0, false));
    }

    @Test
    public void smallAmountFirstOfDay_doesNotRequire() {
        assertFalse(rule.requiresBiometric(1L, 0, false));
        assertFalse(rule.requiresBiometric(500_000L, 0, false));
    }

    @Test
    public void daily_totalExactlyTwentyMillionDoesNotRequire() {
        assertFalse(rule.requiresBiometric(10_000_000L, 10_000_000L, false));
        assertFalse(rule.requiresBiometric(1L, 19_999_999L, false));
    }

    @Test
    public void daily_totalOverTwentyMillionRequires() {
        assertTrue(rule.requiresBiometric(10_000_000L, 10_000_001L, false));
        assertTrue(rule.requiresBiometric(2L, 19_999_999L, false));
    }

    @Test
    public void daily_onceOverThresholdEveryFollowingTransactionRequires() {
        // Đã dùng 25 triệu trong ngày: mọi giao dịch tiếp theo, dù nhỏ, đều cần sinh trắc
        assertTrue(rule.requiresBiometric(1L, 25_000_000L, false));
        assertTrue(rule.requiresBiometric(1L, 20_000_000L, false));
    }

    @Test
    public void newDevice_alwaysRequires() {
        assertTrue(rule.requiresBiometric(1L, 0, true));
        assertTrue(rule.requiresBiometric(10_000_000L, 0, true));
    }

    @Test
    public void reasons_listEveryMatchingCondition() {
        assertTrue(rule.reasons(1_000L, 0, false).isEmpty());
        assertEquals(EnumSet.of(BiometricRule.Reason.AMOUNT_OVER_PER_TXN, BiometricRule.Reason.DAILY_TOTAL_EXCEEDED),
                rule.reasons(25_000_000L, 0, false));
        assertEquals(EnumSet.of(BiometricRule.Reason.NEW_DEVICE), rule.reasons(1_000L, 0, true));
        assertEquals(EnumSet.allOf(BiometricRule.Reason.class), rule.reasons(25_000_000L, 5_000_000L, true));
    }

    @Test
    public void customThresholds_areNotHardcoded() {
        BiometricRule custom = new BiometricRule(5L, 10L);
        assertFalse(custom.requiresBiometric(5L, 0, false));
        assertTrue(custom.requiresBiometric(6L, 0, false));
        assertFalse(custom.requiresBiometric(5L, 5L, false));
        assertTrue(custom.requiresBiometric(5L, 6L, false));
    }

    @Test(expected = ArithmeticException.class)
    public void overflow_isNotSilentlyIgnored() {
        rule.requiresBiometric(1L, Long.MAX_VALUE, false);
    }
}
