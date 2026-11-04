package com.mavbank.domain.banking

import com.mavbank.core.common.AppResult
import com.mavbank.core.model.FaceEnrollmentStatus
import com.mavbank.core.model.Money
import com.mavbank.core.model.Role
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId
import kotlinx.coroutines.flow.Flow

/** Public profile. Identity and biometric state are deliberately separate records. */
data class BankUser(val id: UserId, val role: Role, val fullName: String)
enum class IdentityStatus { NOT_VERIFIED, PENDING, VERIFIED, REJECTED }
data class IdentityProfile(val customerId: UserId, val status: IdentityStatus, val verifiedAtMillis: Long?)
data class BiometricEnrollmentSummary(
    val customerId: UserId,
    val status: FaceEnrollmentStatus,
    val requestedAtMillis: Long?,
    val enrolledAtMillis: Long?
)
enum class EnrollmentRequestStatus { OPEN, COMPLETED, CANCELLED }
data class EnrollmentRequest(
    val id: String,
    val customerId: UserId,
    val officerId: UserId,
    val status: EnrollmentRequestStatus
)
data class CheckingAccount(val id: String, val ownerId: UserId, val number: String, val balance: Money)
data class SavingsAccount(val id: String, val ownerId: UserId, val principal: Money, val status: String)
data class LoanAccount(val id: String, val ownerId: UserId, val outstanding: Money, val status: String)
enum class TransactionStatus { PENDING, SUCCEEDED, FAILED, REVERSED }
enum class TransactionType { TRANSFER, SAVINGS_WITHDRAWAL, LOAN_REPAYMENT, COUNTER_DEPOSIT, COUNTER_WITHDRAWAL, BILL_PAYMENT, MOBILE_TOPUP, FLIGHT_BOOKING, MOVIE_BOOKING, HOTEL_BOOKING, ORDER_PAYMENT }
data class BankTransaction(
    val id: TransactionId,
    val ownerId: UserId,
    val type: TransactionType,
    val status: TransactionStatus,
    val amount: Money,
    val createdAtMillis: Long
)
data class BankNotification(val id: String, val ownerId: UserId, val title: String, val body: String, val read: Boolean)

interface UserRepository {
    suspend fun getUser(id: UserId): AppResult<BankUser>
}
interface IdentityRepository {
    suspend fun getIdentity(customerId: UserId): AppResult<IdentityProfile>
}
interface BiometricStatusRepository {
    suspend fun getSummary(customerId: UserId): AppResult<BiometricEnrollmentSummary>
    fun observeRequests(customerId: UserId): Flow<List<EnrollmentRequest>>
    suspend fun createRequest(customerId: UserId, officerId: UserId): AppResult<EnrollmentRequest>
}
interface BankingRepository {
    fun observeChecking(ownerId: UserId): Flow<List<CheckingAccount>>
    fun observeSavings(ownerId: UserId): Flow<List<SavingsAccount>>
    fun observeLoans(ownerId: UserId): Flow<List<LoanAccount>>
    fun observeTransactions(ownerId: UserId): Flow<List<BankTransaction>>
    fun observeNotifications(ownerId: UserId): Flow<List<BankNotification>>
}

/** Implement at a trusted server boundary; a client must not update balances directly. */
interface MoneyCommandGateway {
    suspend fun submit(command: MoneyCommand): AppResult<TransactionId>
}
sealed interface MoneyCommand {
    val idempotencyKey: TransactionId
    val actorId: UserId
    val deviceId: String

    data class UtilityPayment(
        override val idempotencyKey: TransactionId,
        override val actorId: UserId,
        override val deviceId: String,
        val sourceCheckingId: String,
        val category: UtilityCategory,
        val reference: String,
        val amount: Money
    ) : MoneyCommand

    data class Transfer(
        override val idempotencyKey: TransactionId,
        override val actorId: UserId,
        override val deviceId: String,
        val sourceAccountId: String,
        val recipientBankCode: String,
        val recipientAccountNumber: String,
        val amount: Money
    ) : MoneyCommand

    data class SavingsWithdrawal(
        override val idempotencyKey: TransactionId,
        override val actorId: UserId,
        override val deviceId: String,
        val savingsId: String,
        val destinationCheckingId: String,
        val amount: Money
    ) : MoneyCommand

    data class LoanRepayment(
        override val idempotencyKey: TransactionId,
        override val actorId: UserId,
        override val deviceId: String,
        val loanId: String,
        val sourceCheckingId: String,
        val amount: Money
    ) : MoneyCommand
}
