package com.mavbank.data.session

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.mavbank.core.model.Role
import com.mavbank.core.model.UserId
import com.mavbank.core.common.AppResult
import com.mavbank.core.common.AppError
import com.mavbank.domain.session.Session
import com.mavbank.domain.session.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Session role is loaded from the signed-in user's Firestore profile. */
class FirebaseSessionRepository(private val auth: FirebaseAuth, private val db: FirebaseFirestore) : SessionRepository {
    private val current = MutableStateFlow<Session?>(null)
    override val session: StateFlow<Session?> = current

    init {
        auth.addAuthStateListener { state ->
            val uid = state.currentUser?.uid
            current.value = null
            if (uid != null) {
                db.collection("users").document(uid).get().addOnSuccessListener { profile ->
                    if (state.currentUser?.uid == uid) {
                        val role = runCatching { Role.valueOf(profile.getString("role").orEmpty()) }.getOrNull()
                        current.value = role?.let { Session(UserId(uid), it, newDevice = true) }
                    }
                }
            }
        }
    }

    override suspend fun login(email: String, password: String): AppResult<Session> = try {
        if (email.isBlank() || password.isBlank()) return AppResult.Failure(AppError.Unauthorized)
        val uid = suspendCancellableCoroutine<String> { continuation ->
            auth.signInWithEmailAndPassword(email.trim(), password).addOnCompleteListener { task ->
                if (continuation.isActive) {
                    if (task.isSuccessful) continuation.resume(task.result.user?.uid.orEmpty())
                    else continuation.cancel(task.exception ?: IllegalStateException("Login failed"))
                }
            }
        }
        val role = suspendCancellableCoroutine<Role?> { continuation ->
            db.collection("users").document(uid).get().addOnCompleteListener { task ->
                if (continuation.isActive) continuation.resume(
                    if (task.isSuccessful) runCatching { Role.valueOf(task.result.getString("role").orEmpty()) }.getOrNull() else null
                )
            }
        } ?: return AppResult.Failure(AppError.Unauthorized)
        val value = Session(UserId(uid), role, newDevice = true)
        current.value = value
        AppResult.Success(value)
    } catch (_: Exception) { AppResult.Failure(AppError.Unauthorized) }

    override suspend fun trustCurrentDevice(): AppResult<Unit> = AppResult.Failure(AppError.Unavailable)
    override suspend fun logout() { auth.signOut(); current.value = null }
}
