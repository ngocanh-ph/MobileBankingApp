package com.example.mobilebanking.domain.rules.banking;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;

public class SavingInterestRuleTest {

    @Test
    public void interest_followsPrincipalRateDaysOver365() {
        // 50.000.000 x 5,2% x 181 / 365 = 1.289.315,07
        assertEquals(1_289_315L, SavingInterestRule.interest(50_000_000L, 5.2, 181));
        // đúng 1 năm: tiền gửi x lãi suất
        assertEquals(2_600_000L, SavingInterestRule.interest(50_000_000L, 5.2, 365));
    }

    @Test
    public void interest_roundsHalfUp() {
        // 1.000.000 x 3,65% x 1 / 365 = 100 đúng; 100.000 x 3,65% x 1 / 365 = 10 đúng
        assertEquals(100L, SavingInterestRule.interest(1_000_000L, 3.65, 1));
        // 10 x 36,5% x 1 / 365 = 0,01 -> 0 ; 1.000.000 x 0,0001825% x 1 / 365 = 0,005 -> 0
        assertEquals(0L, SavingInterestRule.interest(10, 36.5, 1));
        // 1.500 x 36,5% x 1 / 365 = 1,5 -> 2 (HALF_UP)
        assertEquals(2L, SavingInterestRule.interest(1_500L, 36.5, 1));
    }

    @Test
    public void interest_isZeroForNonPositiveInputs() {
        assertEquals(0L, SavingInterestRule.interest(0, 5.2, 100));
        assertEquals(0L, SavingInterestRule.interest(1_000_000L, 0, 100));
        assertEquals(0L, SavingInterestRule.interest(1_000_000L, 5.2, 0));
    }

    @Test
    public void termDays_usesCalendarMonths() {
        LocalDate start = LocalDate.of(2026, 10, 17);
        assertEquals(LocalDate.of(2027, 4, 17), SavingInterestRule.maturityDate(start, 6));
        assertEquals(182L, SavingInterestRule.termDays(start, 6));
        assertEquals(365L, SavingInterestRule.termDays(start, 12));
        assertEquals(92L, SavingInterestRule.termDays(start, 3));
    }

    @Test
    public void interestForTerm_andPerMonth() {
        LocalDate start = LocalDate.of(2026, 10, 17);
        long total = SavingInterestRule.interestForTerm(50_000_000L, 5.2, start, 6);
        assertEquals(1_296_438L, total);
        assertEquals(Math.round(total / 6.0), SavingInterestRule.estimatedPerMonth(50_000_000L, 5.2, start, 6));
        assertEquals(0L, SavingInterestRule.estimatedPerMonth(50_000_000L, 5.2, start, 0));
    }
}
