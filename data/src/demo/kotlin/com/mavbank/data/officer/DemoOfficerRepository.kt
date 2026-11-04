package com.mavbank.data.officer

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.IdentityStatus
import com.mavbank.domain.officer.*
import com.mavbank.data.DemoBankData

class DemoOfficerRepository(private val bank: DemoBankData) : OfficerRepository {
    private val customers = linkedMapOf(
        UserId("demo-customer") to OfficerCustomer(UserId("demo-customer"), "Nguyễn Minh An", "0900000000",
            "an@example.com", "TP. Hồ Chí Minh", "079000000001", IdentityStatus.VERIFIED)
    )
    private val rates = linkedMapOf(1 to 3.0, 3 to 3.5, 6 to 4.2, 12 to 5.0)
    fun exists(id: UserId): Boolean = customers.containsKey(id)

    override suspend fun findCustomers(query: String): AppResult<List<OfficerCustomer>> = AppResult.Success(
        customers.values.filter { query.isBlank() || it.fullName.contains(query, true) || it.id.value.contains(query, true) || it.cccdNumber.contains(query) })
    override suspend fun getCustomer(id: UserId): AppResult<OfficerCustomer> = customers[id]?.let { AppResult.Success(it) }
        ?: AppResult.Failure(AppError.Unavailable)
    override suspend fun createCustomer(customer: OfficerCustomer): AppResult<UserId> {
        if (customers.values.any { it.cccdNumber == customer.cccdNumber }) return AppResult.Failure(AppError.Unknown("CCCD đã tồn tại"))
        val id = UserId("demo-customer-${customers.size + 1}")
        customers[id] = customer.copy(id = id, identityStatus = IdentityStatus.NOT_VERIFIED)
        return AppResult.Success(id)
    }
    override suspend fun updateCustomer(customer: OfficerCustomer): AppResult<Unit> {
        val prior = customers[customer.id] ?: return AppResult.Failure(AppError.Unavailable)
        customers[customer.id] = prior.copy(fullName = customer.fullName, phone = customer.phone,
            email = customer.email, address = customer.address)
        return AppResult.Success(Unit)
    }
    override suspend fun updateIdentity(id: UserId, status: IdentityStatus): AppResult<Unit> {
        val prior = customers[id] ?: return AppResult.Failure(AppError.Unavailable)
        customers[id] = prior.copy(identityStatus = status)
        return AppResult.Success(Unit)
    }
    override suspend fun openAccount(id: UserId, product: AccountProduct, initialMinor: Long, termMonths: Int?): AppResult<String> {
        if (!exists(id)) return AppResult.Failure(AppError.Unavailable)
        return AppResult.Success(bank.openOfficerProduct(id, product == AccountProduct.SAVINGS, initialMinor))
    }
    override suspend fun createMortgage(draft: MortgageDraft): AppResult<String> =
        if (exists(draft.customerId)) AppResult.Success(bank.openOfficerMortgage(draft.customerId, draft.principalMinor))
        else AppResult.Failure(AppError.Unavailable)
    override suspend fun getSavingRates(): AppResult<List<SavingRate>> = AppResult.Success(rates.map { SavingRate(it.key, it.value) })
    override suspend fun updateSavingRate(rate: SavingRate): AppResult<Unit> { rates[rate.termMonths] = rate.annualPercent; return AppResult.Success(Unit) }
    override suspend fun counterTransaction(id: UserId, accountId: String, amountMinor: Long, deposit: Boolean,
        idempotencyKey: String): AppResult<String> {
        if (!exists(id)) return AppResult.Failure(AppError.Unauthorized)
        return bank.submitCounter(id, accountId, amountMinor, deposit, idempotencyKey)
    }
}
