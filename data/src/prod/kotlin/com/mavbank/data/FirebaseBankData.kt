package com.mavbank.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.android.gms.tasks.Task
import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.*
import com.mavbank.domain.banking.*
import com.mavbank.domain.branches.Branch
import com.mavbank.domain.branches.BranchDirectory
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Firebase reads stay in the production source set. Sensitive biometric material has no read API here. */
class FirebaseBankData(private val db: FirebaseFirestore) :
    UserRepository, IdentityRepository, BiometricStatusRepository, BankingRepository, MoneyCommandGateway, UtilityCatalog, BranchDirectory {

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            if (continuation.isActive) {
                if (task.isSuccessful) continuation.resume(task.result)
                else continuation.cancel(task.exception ?: IllegalStateException("Firebase request failed"))
            }
        }
    }
    private suspend fun <T> read(block: suspend () -> T): AppResult<T> = try {
        AppResult.Success(block())
    } catch (e: Exception) {
        AppResult.Failure(AppError.Unknown(e.message ?: "Firebase request failed"))
    }
    private fun DocumentSnapshot.string(key: String): String = getString(key).orEmpty()
    private fun DocumentSnapshot.millis(key: String): Long? = getTimestamp(key)?.toDate()?.time
    private fun DocumentSnapshot.money(key: String): Money = Money(getLong(key) ?: 0L)

    override suspend fun getUser(id: UserId): AppResult<BankUser> = read {
        val d = db.collection("users").document(id.value).get().awaitResult()
        BankUser(id, Role.valueOf(d.string("role")), d.string("fullName"))
    }
    override suspend fun getIdentity(customerId: UserId): AppResult<IdentityProfile> = read {
        val d = db.collection("identityProfiles").document(customerId.value).get().awaitResult()
        IdentityProfile(customerId, IdentityStatus.valueOf(d.string("status")), d.millis("verifiedAt"))
    }
    override suspend fun getSummary(customerId: UserId): AppResult<BiometricEnrollmentSummary> = read {
        val d = db.collection("biometricStatuses").document(customerId.value).get().awaitResult()
        BiometricEnrollmentSummary(customerId, FaceEnrollmentStatus.valueOf(d.string("status")), d.millis("requestedAt"), d.millis("enrolledAt"))
    }
    private fun <T> observe(collection: String, ownerId: UserId, mapper: (DocumentSnapshot) -> T): Flow<List<T>> = callbackFlow {
        val registration = db.collection(collection).whereEqualTo("ownerUid", ownerId.value)
            .addSnapshotListener { snapshot: QuerySnapshot?, error ->
                if (error != null) close(error)
                else trySend(snapshot?.documents?.map(mapper).orEmpty())
            }
        awaitClose { registration.remove() }
    }
    override fun observeRequests(customerId: UserId): Flow<List<EnrollmentRequest>> =
        observe("enrollmentRequests", customerId) { d ->
            EnrollmentRequest(d.id, customerId, UserId(d.string("officerUid")), EnrollmentRequestStatus.valueOf(d.string("status")))
        }
    override suspend fun createRequest(customerId: UserId, officerId: UserId): AppResult<EnrollmentRequest> = read {
        val statusRef = db.collection("biometricStatuses").document(customerId.value)
        val current = statusRef.get().awaitResult().getString("status")
        require(current == "NOT_ENROLLED" || current == "RE_ENROLL_REQUIRED") { "Enrollment is not available" }
        val ref = db.collection("enrollmentRequests").document()
        val request = EnrollmentRequest(ref.id, customerId, officerId, EnrollmentRequestStatus.OPEN)
        val batch = db.batch()
        batch.update(statusRef, mapOf("status" to "PENDING", "requestedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
        batch.set(ref, mapOf("ownerUid" to customerId.value, "officerUid" to officerId.value,
            "status" to "OPEN", "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
        batch.commit().awaitResult()
        request
    }
    override fun observeChecking(ownerId: UserId): Flow<List<CheckingAccount>> = observe("accounts", ownerId) { d ->
        CheckingAccount(d.id, ownerId, d.string("number"), d.money("balanceMinor"))
    }
    override fun observeSavings(ownerId: UserId): Flow<List<SavingsAccount>> = observe("savings", ownerId) { d ->
        SavingsAccount(d.id, ownerId, d.money("principalMinor"), d.string("status"))
    }
    override fun observeLoans(ownerId: UserId): Flow<List<LoanAccount>> = observe("loans", ownerId) { d ->
        LoanAccount(d.id, ownerId, d.money("outstandingMinor"), d.string("status"))
    }
    override fun observeTransactions(ownerId: UserId): Flow<List<BankTransaction>> = observe("transactions", ownerId) { d ->
        BankTransaction(TransactionId(d.id), ownerId, TransactionType.valueOf(d.string("type")),
            TransactionStatus.valueOf(d.string("status")), d.money("amountMinor"), d.millis("createdAt") ?: 0L)
    }
    override fun observeNotifications(ownerId: UserId): Flow<List<BankNotification>> = observe("notifications", ownerId) { d ->
        BankNotification(d.id, ownerId, d.string("title"), d.string("body"), d.getBoolean("read") ?: false)
    }
    override suspend fun list(): AppResult<List<Branch>> = read {
        db.collection("branches").get().awaitResult().documents.mapNotNull { d ->
            val latitude = d.getDouble("latitude")
            val longitude = d.getDouble("longitude")
            if (latitude == null || longitude == null) null
            else Branch(d.id, d.string("name"), d.string("address"), latitude, longitude, null)
        }
    }
    override suspend fun submit(command: MoneyCommand): AppResult<TransactionId> =
        AppResult.Failure(AppError.Unavailable) // Requires a trusted command endpoint; never write balances from Android.
    override suspend fun quote(customerId: UserId, category: UtilityCategory, reference: String): AppResult<UtilityQuote> =
        AppResult.Failure(AppError.Unavailable) // Provider quote and reservation require a trusted endpoint.
}
