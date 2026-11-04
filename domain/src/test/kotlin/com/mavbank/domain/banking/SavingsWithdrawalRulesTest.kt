package com.mavbank.domain.banking

import com.mavbank.core.model.Money
import com.mavbank.core.model.UserId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavingsWithdrawalRulesTest {
    private val owner = UserId("owner")
    private val saving = SavingsAccount("s1", owner, Money(1_000_00), "ACTIVE")
    private val checking = CheckingAccount("c1", owner, "1001", Money(0))

    @Test fun onlyPositiveAvailableWholeVndAmountsAreAccepted() {
        assertNull(SavingsWithdrawalRules.amount("0", saving.principal))
        assertNull(SavingsWithdrawalRules.amount("1001", saving.principal))
        assertNull(SavingsWithdrawalRules.amount("1.000", saving.principal))
        assertTrue(SavingsWithdrawalRules.amount("1000", saving.principal) == Money(1_000_00))
    }

    @Test fun destinationMustBeOwnedCheckingAccount() {
        assertTrue(SavingsWithdrawalRules.valid(saving, checking, owner, Money(500_00)))
        assertFalse(SavingsWithdrawalRules.valid(saving, checking.copy(ownerId = UserId("other")), owner, Money(500_00)))
        assertFalse(SavingsWithdrawalRules.valid(saving.copy(status = "CLOSED"), checking, owner, Money(500_00)))
    }
}
