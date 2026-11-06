package com.example.mobilebanking.domain.rules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SavingMinimumBalanceRuleTest {

    @Test
    public void minimumIsOneMillion() {
        assertEquals(1_000_000L, SavingInterestRule.MIN_SAVING_BALANCE);
    }

    @Test
    public void remainingBetweenZeroAndMinimumIsRejected() {
        assertFalse(SavingInterestRule.leavesEnoughPrincipal(5_000_000L, 4_500_000L)); // còn 500.000
        assertFalse(SavingInterestRule.leavesEnoughPrincipal(5_000_000L, 4_000_001L)); // còn 999.999
        assertTrue(SavingInterestRule.leavesEnoughPrincipal(5_000_000L, 4_000_000L)); // còn đúng 1.000.000
        assertTrue(SavingInterestRule.leavesEnoughPrincipal(5_000_000L, 1_000_000L));
        // Rút hết hoặc quá là chuyện của tất toán và kiểm số tiền, không phải của quy tắc này
        assertTrue(SavingInterestRule.leavesEnoughPrincipal(5_000_000L, 5_000_000L));
    }

    @Test
    public void maxPartialWithdrawalKeepsMinimum() {
        assertEquals(4_000_000L, SavingInterestRule.maxPartialWithdrawal(5_000_000L));
        assertEquals(0L, SavingInterestRule.maxPartialWithdrawal(1_000_000L));
        assertEquals(0L, SavingInterestRule.maxPartialWithdrawal(400_000L));
    }
}
