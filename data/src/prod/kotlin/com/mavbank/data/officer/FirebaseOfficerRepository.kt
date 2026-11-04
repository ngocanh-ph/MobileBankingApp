package com.mavbank.data.officer

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.IdentityStatus
import com.mavbank.domain.officer.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Officer reads contain public profile and eKYC status only. Trusted endpoints own account and money writes. */
class FirebaseOfficerRepository(private val db: FirebaseFirestore) : OfficerRepository {
    private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitValue(): T = suspendCancellableCoroutine { c ->
        addOnCompleteListener { if (c.isActive) {
            if (it.isSuccessful) c.resume(it.result) else c.cancel(it.exception ?: IllegalStateException("Firebase error"))
        } }
    }
    private suspend fun <T> read(block: suspend () -> T): AppResult<T> = try { AppResult.Success(block()) }
        catch (e: Exception) { AppResult.Failure(AppError.Unknown(e.message ?: "Không đọc được dữ liệu")) }
    override suspend fun findCustomers(query: String): AppResult<List<OfficerCustomer>> = read {
        val docs = db.collection("users").whereEqualTo("role", "CUSTOMER").limit(100).get().awaitValue().documents
        docs.mapNotNull { doc -> (getCustomer(UserId(doc.id)) as? AppResult.Success)?.value }
            .filter { query.isBlank() || it.id.value.contains(query, true) || it.fullName.contains(query, true) || it.cccdNumber.contains(query) }
    }
    override suspend fun getCustomer(id: UserId): AppResult<OfficerCustomer> = read {
        val user = db.collection("users").document(id.value).get().awaitValue()
        require(user.exists() && user.getString("role") == "CUSTOMER") { "Không tìm thấy khách hàng" }
        val identity = db.collection("identityProfiles").document(id.value).get().awaitValue()
        OfficerCustomer(id, user.getString("fullName").orEmpty(), user.getString("phone").orEmpty(),
            user.getString("email").orEmpty(), user.getString("address").orEmpty(),
            identity.getString("cccdNumber").orEmpty(),
            IdentityStatus.valueOf(identity.getString("status") ?: "NOT_VERIFIED"))
    }
    override suspend fun createCustomer(customer: OfficerCustomer): AppResult<UserId> = AppResult.Failure(AppError.Unavailable)
    override suspend fun updateCustomer(customer: OfficerCustomer): AppResult<Unit> = read {
        db.collection("users").document(customer.id.value).update(mapOf("fullName" to customer.fullName,
            "phone" to customer.phone, "email" to customer.email, "address" to customer.address)).awaitValue()
        Unit
    }
    override suspend fun updateIdentity(id: UserId, status: IdentityStatus): AppResult<Unit> = read {
        val fields = mutableMapOf<String, Any>("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
        if (status == IdentityStatus.VERIFIED) fields["verifiedAt"] = FieldValue.serverTimestamp()
        db.collection("identityProfiles").document(id.value).update(fields).awaitValue()
        Unit
    }
    override suspend fun openAccount(id: UserId, product: AccountProduct, initialMinor: Long, termMonths: Int?): AppResult<String> = AppResult.Failure(AppError.Unavailable)
    override suspend fun createMortgage(draft: MortgageDraft): AppResult<String> = AppResult.Failure(AppError.Unavailable)
    override suspend fun getSavingRates(): AppResult<List<SavingRate>> = read {
        db.collection("interestRates").get().awaitValue().documents.mapNotNull { d ->
            val term = d.getLong("termMonths")?.toInt(); val rate = d.getDouble("annualPercent")
            if (term != null && rate != null) SavingRate(term, rate) else null
        }.sortedBy { it.termMonths }
    }
    override suspend fun updateSavingRate(rate: SavingRate): AppResult<Unit> = read {
        db.collection("interestRates").document(rate.termMonths.toString()).set(mapOf(
            "termMonths" to rate.termMonths, "annualPercent" to rate.annualPercent,
            "updatedAt" to FieldValue.serverTimestamp())).awaitValue()
        Unit
    }
    override suspend fun counterTransaction(id: UserId, accountId: String, amountMinor: Long, deposit: Boolean,
        idempotencyKey: String): AppResult<String> = AppResult.Failure(AppError.Unavailable)
}
