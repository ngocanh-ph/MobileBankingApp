package com.mavbank.domain.officer

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Role
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.IdentityStatus
import com.mavbank.domain.session.SessionRepository

data class OfficerCustomer(val id: UserId, val fullName: String, val phone: String, val email: String,
    val address: String, val cccdNumber: String, val identityStatus: IdentityStatus)
data class SavingRate(val termMonths: Int, val annualPercent: Double)
enum class AccountProduct { CHECKING, SAVINGS }
data class MortgageDraft(val customerId: UserId, val principalMinor: Long, val termMonths: Int,
    val annualPercent: Double, val collateralDescription: String)

/** Only public customer details and identity status cross this contract. Face material has no field or read method. */
interface OfficerRepository {
    suspend fun findCustomers(query: String): AppResult<List<OfficerCustomer>>
    suspend fun getCustomer(id: UserId): AppResult<OfficerCustomer>
    suspend fun createCustomer(customer: OfficerCustomer): AppResult<UserId>
    suspend fun updateCustomer(customer: OfficerCustomer): AppResult<Unit>
    suspend fun updateIdentity(id: UserId, status: IdentityStatus): AppResult<Unit>
    suspend fun openAccount(id: UserId, product: AccountProduct, initialMinor: Long, termMonths: Int?): AppResult<String>
    suspend fun createMortgage(draft: MortgageDraft): AppResult<String>
    suspend fun getSavingRates(): AppResult<List<SavingRate>>
    suspend fun updateSavingRate(rate: SavingRate): AppResult<Unit>
    suspend fun counterTransaction(id: UserId, accountId: String, amountMinor: Long, deposit: Boolean,
        idempotencyKey: String): AppResult<String>
}

/** Every operation checks the live session, including reads. Product opening depends on eKYC only. */
class OfficerOperations(private val sessions: SessionRepository, private val repository: OfficerRepository) {
    private suspend fun <T> guarded(action: suspend () -> AppResult<T>): AppResult<T> =
        if (sessions.session.value?.role == Role.OFFICER) action() else AppResult.Failure(AppError.Unauthorized)

    suspend fun findCustomers(query: String) = guarded { repository.findCustomers(query.trim()) }
    suspend fun getCustomer(id: UserId) = guarded { repository.getCustomer(id) }
    suspend fun createCustomer(customer: OfficerCustomer) = guarded {
        if (customer.fullName.isBlank() || customer.cccdNumber.isBlank()) AppResult.Failure(AppError.Unknown("Thiếu họ tên hoặc số CCCD"))
        else repository.createCustomer(customer)
    }
    suspend fun updateCustomer(customer: OfficerCustomer) = guarded { repository.updateCustomer(customer) }
    suspend fun updateIdentity(id: UserId, status: IdentityStatus) = guarded { repository.updateIdentity(id, status) }
    suspend fun openAccount(id: UserId, product: AccountProduct, initialMinor: Long = 0, termMonths: Int? = null): AppResult<String> = guarded {
        if (initialMinor < 0 || (product == AccountProduct.SAVINGS && (initialMinor <= 0 || (termMonths ?: 0) <= 0)))
            return@guarded AppResult.Failure(AppError.Unknown("Số tiền hoặc kỳ hạn không hợp lệ"))
        when (val customer = repository.getCustomer(id)) {
            is AppResult.Failure -> customer
            is AppResult.Success -> if (customer.value.identityStatus == IdentityStatus.VERIFIED)
                repository.openAccount(id, product, initialMinor, termMonths)
            else AppResult.Failure(AppError.Unauthorized)
        }
    }
    suspend fun createMortgage(draft: MortgageDraft): AppResult<String> = guarded {
        if (draft.principalMinor <= 0 || draft.termMonths <= 0 || draft.annualPercent <= 0 || draft.collateralDescription.isBlank())
            return@guarded AppResult.Failure(AppError.Unknown("Thông tin khoản vay không hợp lệ"))
        when (val customer = repository.getCustomer(draft.customerId)) {
            is AppResult.Failure -> customer
            is AppResult.Success -> if (customer.value.identityStatus == IdentityStatus.VERIFIED) repository.createMortgage(draft)
            else AppResult.Failure(AppError.Unauthorized)
        }
    }
    suspend fun getSavingRates() = guarded { repository.getSavingRates() }
    suspend fun updateSavingRate(rate: SavingRate) = guarded {
        if (rate.termMonths <= 0 || rate.annualPercent !in 0.0..30.0)
            AppResult.Failure(AppError.Unknown("Lãi suất không hợp lệ")) else repository.updateSavingRate(rate)
    }
    suspend fun counterTransaction(id: UserId, accountId: String, amountMinor: Long, deposit: Boolean,
        idempotencyKey: String): AppResult<String> = guarded {
        if (accountId.isBlank() || amountMinor <= 0 || idempotencyKey.isBlank())
            AppResult.Failure(AppError.Unknown("Giao dịch không hợp lệ"))
        else repository.counterTransaction(id, accountId, amountMinor, deposit, idempotencyKey)
    }
}
