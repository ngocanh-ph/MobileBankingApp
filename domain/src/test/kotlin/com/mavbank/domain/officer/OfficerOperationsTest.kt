package com.mavbank.domain.officer

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Role
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.IdentityStatus
import com.mavbank.domain.session.Session
import com.mavbank.domain.session.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OfficerOperationsTest {
    private val customer = OfficerCustomer(UserId("customer"), "An", "", "", "", "123", IdentityStatus.VERIFIED)
    private class Sessions(role: Role) : SessionRepository {
        override val session = MutableStateFlow<Session?>(Session(UserId("actor"), role))
        override suspend fun login(email: String, password: String): AppResult<Session> = AppResult.Failure(AppError.Unavailable)
        override suspend fun trustCurrentDevice(): AppResult<Unit> = AppResult.Failure(AppError.Unavailable)
        override suspend fun logout() { session.value = null }
    }
    private class Fake(private var customer: OfficerCustomer) : OfficerRepository {
        var opened = 0
        override suspend fun findCustomers(query: String) = AppResult.Success(listOf(customer))
        override suspend fun getCustomer(id: UserId) = AppResult.Success(customer)
        override suspend fun createCustomer(customer: OfficerCustomer) = AppResult.Success(customer.id)
        override suspend fun updateCustomer(customer: OfficerCustomer) = AppResult.Success(Unit)
        override suspend fun updateIdentity(id: UserId, status: IdentityStatus) = AppResult.Success(Unit)
        override suspend fun openAccount(id: UserId, product: AccountProduct, initialMinor: Long, termMonths: Int?): AppResult<String> {
            opened++; return AppResult.Success("account")
        }
        override suspend fun createMortgage(draft: MortgageDraft) = AppResult.Success("loan")
        override suspend fun getSavingRates() = AppResult.Success(emptyList<SavingRate>())
        override suspend fun updateSavingRate(rate: SavingRate) = AppResult.Success(Unit)
        override suspend fun counterTransaction(id: UserId, accountId: String, amountMinor: Long, deposit: Boolean, idempotencyKey: String) = AppResult.Success("txn")
    }
    @Test fun customerCannotReadOrOpen() = runBlocking {
        val fake = Fake(customer); val operations = OfficerOperations(Sessions(Role.CUSTOMER), fake)
        assertEquals(AppResult.Failure(AppError.Unauthorized), operations.findCustomers(""))
        assertEquals(AppResult.Failure(AppError.Unauthorized), operations.openAccount(customer.id, AccountProduct.CHECKING))
        assertEquals(0, fake.opened)
    }
    @Test fun verifiedIdentityOpensWithoutFaceRequirement() = runBlocking {
        val fake = Fake(customer); val operations = OfficerOperations(Sessions(Role.OFFICER), fake)
        assertEquals(AppResult.Success("account"), operations.openAccount(customer.id, AccountProduct.CHECKING))
        assertEquals(1, fake.opened)
    }
    @Test fun unverifiedIdentityCannotOpen() = runBlocking {
        val fake = Fake(customer.copy(identityStatus = IdentityStatus.PENDING))
        val operations = OfficerOperations(Sessions(Role.OFFICER), fake)
        assertEquals(AppResult.Failure(AppError.Unauthorized), operations.openAccount(customer.id, AccountProduct.CHECKING))
        assertEquals(0, fake.opened)
    }
}
