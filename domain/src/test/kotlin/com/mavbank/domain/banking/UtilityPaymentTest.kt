package com.mavbank.domain.banking

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Money
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId
import org.junit.Assert.*
import org.junit.Test

class UtilityPaymentTest {
    private val customer = UserId("customer")
    @Test fun invalidReferenceNeverRequestsQuote() {
        var called = false
        val catalog = object : UtilityCatalog {
            override suspend fun quote(customerId: UserId, category: UtilityCategory, reference: String): AppResult<UtilityQuote> {
                called = true
                return AppResult.Failure(AppError.Unavailable)
            }
        }
        val result = runSuspend { PrepareUtilityPayment(catalog).prepare(customer, UtilityCategory.ELECTRICITY, " ") }
        assertTrue(result is AppResult.Failure)
        assertFalse(called)
    }

    @Test fun invalidPaymentNeverReachesGateway() {
        var called = false
        val gateway = object : MoneyCommandGateway {
            override suspend fun submit(command: MoneyCommand): AppResult<TransactionId> {
                called = true
                return AppResult.Success(command.idempotencyKey)
            }
        }
        val command = MoneyCommand.UtilityPayment(TransactionId("key"), customer, "device", "account",
            UtilityCategory.ORDER, "", Money(100))
        assertTrue(runSuspend { SubmitUtilityPayment(gateway).submit(command) } is AppResult.Failure)
        assertFalse(called)
    }

    private fun <T> runSuspend(block: suspend () -> T): T = kotlinx.coroutines.runBlocking { block() }
}
