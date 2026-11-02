package com.example.mobilebanking.domain.rules.banking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

public class MonthlyInterestScheduleTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 31);

    @Test
    public void lastCumulativeEqualsInterestAtMaturity_andRowsSumToIt() {
        long principal = 50_000_000L;
        double rate = 5.6;
        List<MonthlyInterestSchedule.Row> rows = MonthlyInterestSchedule.build(principal, rate, START, 12);
        assertEquals(12, rows.size());
        long sum = 0;
        for (MonthlyInterestSchedule.Row row : rows) {
            sum += row.getInterest();
            assertEquals(sum, row.getCumulative());
        }
        assertEquals(InterestCalculator.interestAtMaturity(principal, rate, START, 12), rows.get(11).getCumulative());
    }

    @Test
    public void monthsFollowCalendarMonths_andLastRowEndsAtMaturity() {
        List<MonthlyInterestSchedule.Row> rows = MonthlyInterestSchedule.build(10_000_000L, 6.0, START, 3);
        assertEquals(1, rows.get(0).getMonth());
        assertEquals(START, rows.get(0).getFrom());
        assertEquals(LocalDate.of(2026, 2, 28), rows.get(0).getTo()); // 31/1 + 1 tháng kẹp về cuối tháng 2
        assertEquals(rows.get(0).getTo(), rows.get(1).getFrom());
        assertEquals(SavingInterestRule.maturityDate(START, 3), rows.get(2).getTo());
    }

    @Test
    public void everyMonthHasPositiveInterest_whenRateAndPrincipalArePositive() {
        for (MonthlyInterestSchedule.Row row : MonthlyInterestSchedule.build(1_000_000L, 4.5, START, 24)) {
            assertTrue("tháng " + row.getMonth(), row.getInterest() > 0);
        }
    }

    @Test
    public void zeroRateOrEmptyTerm() {
        for (MonthlyInterestSchedule.Row row : MonthlyInterestSchedule.build(5_000_000L, 0, START, 6)) {
            assertEquals(0, row.getInterest());
            assertEquals(0, row.getCumulative());
        }
        assertTrue(MonthlyInterestSchedule.build(5_000_000L, 5.0, START, 0).isEmpty());
    }

    @Test
    public void elapsedMeansTheMonthHasFullyPassed() {
        MonthlyInterestSchedule.Row first = MonthlyInterestSchedule.build(10_000_000L, 6.0,
                LocalDate.of(2026, 3, 10), 6).get(0);
        assertFalse(first.isElapsed(LocalDate.of(2026, 4, 9)));
        assertTrue(first.isElapsed(LocalDate.of(2026, 4, 10)));
    }
}
