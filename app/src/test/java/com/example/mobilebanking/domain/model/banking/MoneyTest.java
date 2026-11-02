package com.example.mobilebanking.domain.model.banking;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MoneyTest {

    @Test
    public void format_groupsThousandsWithDots() {
        assertEquals("0 ₫", Money.format(0));
        assertEquals("999 ₫", Money.format(999));
        assertEquals("1.000 ₫", Money.format(1_000));
        assertEquals("35.430 ₫", Money.format(35_430));
        assertEquals("1.234.567 ₫", Money.format(1_234_567));
        assertEquals("55.255.000 ₫", Money.format(55_255_000));
        assertEquals("850.000.000 ₫", Money.format(850_000_000L));
    }

    @Test
    public void format_negativeUsesMinusSign() {
        assertEquals("−842.000 ₫", Money.format(-842_000));
        assertEquals("−1 ₫", Money.format(-1));
    }

    @Test
    public void format_handlesLongExtremes() {
        assertEquals("9.223.372.036.854.775.807 ₫", Money.format(Long.MAX_VALUE));
        assertEquals("−9.223.372.036.854.775.808 ₫", Money.format(Long.MIN_VALUE));
    }

    @Test
    public void formatSigned_addsDirectionSign() {
        assertEquals("+5.500.000 ₫", Money.formatSigned(5_500_000, true));
        assertEquals("−2.000.000 ₫", Money.formatSigned(2_000_000, false));
        assertEquals("−2.000.000 ₫", Money.formatSigned(-2_000_000, false));
    }

    @Test
    public void formatPlain_hasNoCurrencySymbol() {
        assertEquals("0", Money.formatPlain(0));
        assertEquals("12.000.000", Money.formatPlain(12_000_000L));
        assertEquals("−500", Money.formatPlain(-500L));
    }

    @Test
    public void sum_addsExactly() {
        assertEquals(55_255_000L, Money.sum(4_055_000L, 1_200_000L, 50_000_000L));
    }

    @Test(expected = ArithmeticException.class)
    public void sum_throwsOnOverflow() {
        Money.sum(Long.MAX_VALUE, 1);
    }
}
