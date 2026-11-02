package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.FeeTable;
import static org.junit.Assert.assertEquals;

import com.example.mobilebanking.domain.model.banking.Policy;

import org.junit.Test;

import java.util.Arrays;

public class FeeCalculatorTest {

    private final FeeCalculator calculator = new FeeCalculator(Policy.simulatedDefault().getFeeTable());

    @Test
    public void internal_isFree() {
        assertEquals(0L, calculator.calculate(true, 1L));
        assertEquals(0L, calculator.calculate(true, 10_000_000L));
        assertEquals(0L, calculator.calculate(true, 500_000_000L));
    }

    @Test
    public void external_belowTenMillionIs1100() {
        assertEquals(1_100L, calculator.calculate(false, 0L));
        assertEquals(1_100L, calculator.calculate(false, 1L));
        assertEquals(1_100L, calculator.calculate(false, 9_999_999L));
    }

    @Test
    public void external_fromTenMillionIs5500() {
        assertEquals(5_500L, calculator.calculate(false, 10_000_000L));
        assertEquals(5_500L, calculator.calculate(false, 10_000_001L));
        assertEquals(5_500L, calculator.calculate(false, 500_000_000L));
    }

    @Test
    public void minExternalFee_isLowestTier() {
        assertEquals(1_100L, calculator.minExternalFee());
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeAmount_isRejected() {
        calculator.calculate(false, -1L);
    }

    @Test
    public void tiers_areSortedEvenIfGivenOutOfOrder() {
        FeeTable table = new FeeTable(0L, Arrays.asList(
                new FeeTable.Tier(1_000L, 300L), new FeeTable.Tier(0L, 100L), new FeeTable.Tier(5_000L, 500L)));
        FeeCalculator custom = new FeeCalculator(table);
        assertEquals(100L, custom.calculate(false, 999L));
        assertEquals(300L, custom.calculate(false, 1_000L));
        assertEquals(300L, custom.calculate(false, 4_999L));
        assertEquals(500L, custom.calculate(false, 5_000L));
    }

    @Test(expected = IllegalArgumentException.class)
    public void table_firstTierMustStartAtZero() {
        new FeeTable(0L, Arrays.asList(new FeeTable.Tier(1L, 100L)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void table_rejectsNegativeFee() {
        new FeeTable.Tier(0L, -1L);
    }
}
