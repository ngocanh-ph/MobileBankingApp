package com.mavbank.data

import com.mavbank.core.common.AppResult
import com.mavbank.core.common.AppError
import com.mavbank.core.model.FaceEnrollmentStatus
import com.mavbank.core.model.Money
import com.mavbank.core.model.Role
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.*
import com.mavbank.domain.branches.Branch
import com.mavbank.domain.branches.BranchDirectory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Deterministic data for the demo flavor. No Firebase instance is constructed. */
class DemoBankData : UserRepository, IdentityRepository, BiometricStatusRepository, BankingRepository, MoneyCommandGateway, UtilityCatalog, BranchDirectory {
    companion object {
        val CUSTOMER = UserId("demo-customer")
        val OFFICER = UserId("demo-officer")
    }

    private val users = mapOf(
        CUSTOMER to BankUser(CUSTOMER, Role.CUSTOMER, "Nguyễn Minh An"),
        OFFICER to BankUser(OFFICER, Role.OFFICER, "Trần Thu Hà")
    )
    private val requests = MutableStateFlow<List<EnrollmentRequest>>(emptyList())
    private val faceStatus = MutableStateFlow(FaceEnrollmentStatus.NOT_ENROLLED)
    private val checking = MutableStateFlow(listOf(
        CheckingAccount("checking-1", CUSTOMER, "1000000001", Money(24_500_000_00)),
        CheckingAccount("checking-2", CUSTOMER, "1000000002", Money(8_200_000_00))
    ))
    private val savings = MutableStateFlow(listOf(
        SavingsAccount("saving-1", CUSTOMER, Money(50_000_000_00), "ACTIVE"),
        SavingsAccount("saving-2", CUSTOMER, Money(12_000_000_00), "ACTIVE")
    ))
    private val loans = MutableStateFlow(listOf(
        LoanAccount("loan-1", CUSTOMER, Money(180_000_000_00), "ACTIVE"),
        LoanAccount("loan-2", CUSTOMER, Money(45_000_000_00), "ACTIVE")
    ))
    private val transactions = MutableStateFlow(listOf(
        BankTransaction(TransactionId("demo-tx-1"), CUSTOMER, TransactionType.TRANSFER, TransactionStatus.SUCCEEDED, Money(2_000_000_00), 1_730_000_000_000),
        BankTransaction(TransactionId("demo-tx-2"), CUSTOMER, TransactionType.SAVINGS_WITHDRAWAL, TransactionStatus.SUCCEEDED, Money(1_000_000_00), 1_730_100_000_000)
    ))
    private val notifications = MutableStateFlow(listOf(
        BankNotification("demo-notification-1", CUSTOMER, "Tiết kiệm sắp đến hạn", "Kiểm tra sổ tiết kiệm của bạn", false)
    ))
    private val submitted = mutableMapOf<TransactionId, MoneyCommand>()
    private data class CounterCommand(val ownerId: UserId, val accountId: String, val amountMinor: Long, val deposit: Boolean)
    private val counterSubmitted = mutableMapOf<String, Pair<CounterCommand, String>>()

    fun openOfficerProduct(ownerId: UserId, savingsProduct: Boolean, amountMinor: Long): String = synchronized(this) {
        if (savingsProduct) {
            val id = "saving-${savings.value.size + 1}"
            savings.value = savings.value + SavingsAccount(id, ownerId, Money(amountMinor), "ACTIVE")
            id
        } else {
            val id = "checking-${checking.value.size + 1}"
            checking.value = checking.value + CheckingAccount(id, ownerId, "10000000${checking.value.size + 1}", Money(0))
            id
        }
    }

    fun openOfficerMortgage(ownerId: UserId, principalMinor: Long): String = synchronized(this) {
        val id = "loan-${loans.value.size + 1}"
        loans.value = loans.value + LoanAccount(id, ownerId, Money(principalMinor), "ACTIVE")
        id
    }

    fun submitCounter(ownerId: UserId, accountId: String, amountMinor: Long, deposit: Boolean, key: String): AppResult<String> = synchronized(this) {
        val draft = CounterCommand(ownerId, accountId, amountMinor, deposit)
        counterSubmitted[key]?.let { return@synchronized if (it.first == draft) AppResult.Success(it.second)
            else AppResult.Failure(AppError.Unknown("Khóa giao dịch đã dùng với nội dung khác")) }
        val account = checking.value.find { it.id == accountId && it.ownerId == ownerId }
            ?: return@synchronized AppResult.Failure(AppError.Unauthorized)
        if (amountMinor <= 0 || (!deposit && account.balance.minorUnits < amountMinor))
            return@synchronized AppResult.Failure(AppError.Unknown("Số tiền hoặc số dư không hợp lệ"))
        val id = "demo-counter-${counterSubmitted.size + 1}"
        val balance = account.balance.minorUnits + if (deposit) amountMinor else -amountMinor
        checking.value = checking.value.map { if (it.id == accountId) it.copy(balance = Money(balance)) else it }
        transactions.value = transactions.value + BankTransaction(TransactionId(id), ownerId,
            if (deposit) TransactionType.COUNTER_DEPOSIT else TransactionType.COUNTER_WITHDRAWAL,
            TransactionStatus.SUCCEEDED, Money(amountMinor), System.currentTimeMillis())
        counterSubmitted[key] = draft to id
        AppResult.Success(id)
    }

    override suspend fun getUser(id: UserId): AppResult<BankUser> = users[id]?.let { AppResult.Success(it) }
        ?: AppResult.Failure(com.mavbank.core.common.AppError.Unavailable)
    override suspend fun getIdentity(customerId: UserId): AppResult<IdentityProfile> =
        if (customerId == CUSTOMER) AppResult.Success(IdentityProfile(customerId, IdentityStatus.VERIFIED, 1_729_000_000_000))
        else AppResult.Failure(AppError.Unavailable)
    override suspend fun getSummary(customerId: UserId): AppResult<BiometricEnrollmentSummary> =
        if (customerId == CUSTOMER) AppResult.Success(BiometricEnrollmentSummary(customerId, faceStatus.value, null, null))
        else AppResult.Failure(AppError.Unavailable)
    override fun observeRequests(customerId: UserId): Flow<List<EnrollmentRequest>> = requests.map { list -> list.filter { it.customerId == customerId } }
    override suspend fun createRequest(customerId: UserId, officerId: UserId): AppResult<EnrollmentRequest> {
        if (customerId != CUSTOMER || officerId != OFFICER) return AppResult.Failure(AppError.Unauthorized)
        if (faceStatus.value !in setOf(FaceEnrollmentStatus.NOT_ENROLLED, FaceEnrollmentStatus.RE_ENROLL_REQUIRED))
            return AppResult.Failure(AppError.Unknown("Enrollment is already pending or complete"))
        val request = EnrollmentRequest("demo-request-${requests.value.size + 1}", customerId, officerId, EnrollmentRequestStatus.OPEN)
        requests.value = requests.value + request
        faceStatus.value = FaceEnrollmentStatus.PENDING
        return AppResult.Success(request)
    }
    override fun observeChecking(ownerId: UserId): Flow<List<CheckingAccount>> = checking.map { list -> list.filter { it.ownerId == ownerId } }
    override fun observeSavings(ownerId: UserId): Flow<List<SavingsAccount>> = savings.map { list -> list.filter { it.ownerId == ownerId } }
    override fun observeLoans(ownerId: UserId): Flow<List<LoanAccount>> = loans.map { list -> list.filter { it.ownerId == ownerId } }
    override fun observeTransactions(ownerId: UserId): Flow<List<BankTransaction>> = transactions.map { list -> list.filter { it.ownerId == ownerId } }
    override fun observeNotifications(ownerId: UserId): Flow<List<BankNotification>> = notifications.map { list -> list.filter { it.ownerId == ownerId } }
    override suspend fun list(): AppResult<List<Branch>> = AppResult.Success(listOf(
        Branch("demo-hcm-1", "MAV Bank · Quận 1", "Nguyễn Huệ, Quận 1, TP. Hồ Chí Minh", 10.7731, 106.7033, null),
        Branch("demo-hcm-2", "MAV Bank · Quận 7", "Nguyễn Hữu Thọ, Quận 7, TP. Hồ Chí Minh", 10.7325, 106.6992, null),
        Branch("demo-hcm-3", "MAV Bank · Thủ Đức", "Võ Văn Ngân, TP. Thủ Đức", 10.8505, 106.7717, null)
    ))
    private fun utilityAmount(category: UtilityCategory): Money = Money((when (category) {
        UtilityCategory.ELECTRICITY -> 425_000L
        UtilityCategory.WATER -> 160_000L
        UtilityCategory.MOBILE_TOPUP -> 100_000L
        UtilityCategory.FLIGHT -> 1_850_000L
        UtilityCategory.MOVIE -> 120_000L
        UtilityCategory.HOTEL -> 950_000L
        UtilityCategory.ORDER -> 275_000L
    }) * 100)

    override suspend fun quote(customerId: UserId, category: UtilityCategory, reference: String): AppResult<UtilityQuote> {
        if (customerId != CUSTOMER || reference.isBlank()) return AppResult.Failure(AppError.Unauthorized)
        return AppResult.Success(UtilityQuote(category, reference.trim(), utilityAmount(category)))
    }
    override suspend fun submit(command: MoneyCommand): AppResult<TransactionId> = synchronized(submitted) {
        if (command.actorId != CUSTOMER || command.deviceId.isBlank()) return@synchronized AppResult.Failure(AppError.Unauthorized)
        val prior = submitted[command.idempotencyKey]
        if (prior != null) return@synchronized if (prior == command) AppResult.Success(command.idempotencyKey)
            else AppResult.Failure(AppError.Unknown("Idempotency key reused with different command"))
        val amount = when (command) {
            is MoneyCommand.Transfer -> command.amount
            is MoneyCommand.SavingsWithdrawal -> command.amount
            is MoneyCommand.LoanRepayment -> command.amount
            is MoneyCommand.UtilityPayment -> command.amount
        }
        if (amount.minorUnits <= 0 || amount.currency != "VND") return@synchronized AppResult.Failure(AppError.Unknown("Invalid amount"))
        when (command) {
            is MoneyCommand.Transfer -> {
                val source = checking.value.find { it.id == command.sourceAccountId }
                    ?: return@synchronized AppResult.Failure(AppError.Unavailable)
                if (source.balance.minorUnits < amount.minorUnits) return@synchronized AppResult.Failure(AppError.Unknown("Insufficient funds"))
                checking.value = checking.value.map { if (it.id == source.id) it.copy(balance = Money(it.balance.minorUnits - amount.minorUnits)) else it }
            }
            is MoneyCommand.SavingsWithdrawal -> {
                val source = savings.value.find { it.id == command.savingsId }
                    ?: return@synchronized AppResult.Failure(AppError.Unavailable)
                if (checking.value.none { it.id == command.destinationCheckingId } || source.principal.minorUnits < amount.minorUnits)
                    return@synchronized AppResult.Failure(AppError.Unknown("Invalid destination or insufficient savings"))
                savings.value = savings.value.map { if (it.id == source.id) it.copy(principal = Money(it.principal.minorUnits - amount.minorUnits)) else it }
                checking.value = checking.value.map { if (it.id == command.destinationCheckingId) it.copy(balance = Money(it.balance.minorUnits + amount.minorUnits)) else it }
            }
            is MoneyCommand.LoanRepayment -> {
                val source = checking.value.find { it.id == command.sourceCheckingId }
                    ?: return@synchronized AppResult.Failure(AppError.Unavailable)
                val loan = loans.value.find { it.id == command.loanId }
                    ?: return@synchronized AppResult.Failure(AppError.Unavailable)
                if (source.balance.minorUnits < amount.minorUnits || loan.outstanding.minorUnits < amount.minorUnits)
                    return@synchronized AppResult.Failure(AppError.Unknown("Invalid repayment amount"))
                checking.value = checking.value.map { if (it.id == source.id) it.copy(balance = Money(it.balance.minorUnits - amount.minorUnits)) else it }
                loans.value = loans.value.map { if (it.id == loan.id) it.copy(outstanding = Money(it.outstanding.minorUnits - amount.minorUnits)) else it }
            }
            is MoneyCommand.UtilityPayment -> {
                val source = checking.value.find { it.id == command.sourceCheckingId && it.ownerId == command.actorId }
                    ?: return@synchronized AppResult.Failure(AppError.Unauthorized)
                if (command.reference.isBlank() || command.amount != utilityAmount(command.category) ||
                    source.balance.minorUnits < amount.minorUnits)
                    return@synchronized AppResult.Failure(AppError.Unknown("Invalid payment or insufficient funds"))
                checking.value = checking.value.map { if (it.id == source.id) it.copy(balance = Money(it.balance.minorUnits - amount.minorUnits)) else it }
            }
        }
        submitted[command.idempotencyKey] = command
        val type = when (command) {
            is MoneyCommand.Transfer -> TransactionType.TRANSFER
            is MoneyCommand.SavingsWithdrawal -> TransactionType.SAVINGS_WITHDRAWAL
            is MoneyCommand.LoanRepayment -> TransactionType.LOAN_REPAYMENT
            is MoneyCommand.UtilityPayment -> when (command.category) {
                UtilityCategory.ELECTRICITY, UtilityCategory.WATER -> TransactionType.BILL_PAYMENT
                UtilityCategory.MOBILE_TOPUP -> TransactionType.MOBILE_TOPUP
                UtilityCategory.FLIGHT -> TransactionType.FLIGHT_BOOKING
                UtilityCategory.MOVIE -> TransactionType.MOVIE_BOOKING
                UtilityCategory.HOTEL -> TransactionType.HOTEL_BOOKING
                UtilityCategory.ORDER -> TransactionType.ORDER_PAYMENT
            }
        }
        transactions.value = transactions.value + BankTransaction(command.idempotencyKey, CUSTOMER, type, TransactionStatus.SUCCEEDED, amount, System.currentTimeMillis())
        AppResult.Success(command.idempotencyKey)
    }
}
