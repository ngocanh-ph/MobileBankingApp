package com.mavbank.data

import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Money
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.MoneyCommand
import com.mavbank.domain.banking.UtilityCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class UtilityPaymentDemoTest {
    @Test fun utilityPaymentDebitsOnceAndChecksOwnership() = runBlocking {
        val data = DemoBankData()
        val before = data.observeChecking(DemoBankData.CUSTOMER).first().first().balance.minorUnits
        val command = MoneyCommand.UtilityPayment(TransactionId("utility-1"), DemoBankData.CUSTOMER,
            "device-1", "checking-1", UtilityCategory.ELECTRICITY, "EVN-1", Money(425_000_00))
        assertTrue(data.submit(command) is AppResult.Success)
        assertTrue(data.submit(command) is AppResult.Success)
        assertEquals(before - 425_000_00, data.observeChecking(DemoBankData.CUSTOMER).first().first().balance.minorUnits)
        assertTrue(data.submit(command.copy(idempotencyKey = TransactionId("utility-2"), actorId = UserId("other"))) is AppResult.Failure)
        assertTrue(data.submit(command.copy(idempotencyKey = TransactionId("utility-3"), sourceCheckingId = "checking-unknown")) is AppResult.Failure)
        assertTrue(data.submit(command.copy(idempotencyKey = TransactionId("utility-4"), amount = Money(1_00))) is AppResult.Failure)
    }
}
