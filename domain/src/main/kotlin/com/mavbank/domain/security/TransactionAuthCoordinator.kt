package com.mavbank.domain.security

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Money
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AuthChallenge(val id: TransactionId, val customerId: UserId, val amount: Money, val newDevice: Boolean, val revision: String)
enum class AuthStep { REVIEW, FACE, SMART_OTP, SUBMITTING, RESULT }

/** The server's signed decision is authoritative; the client never owns a high-value threshold. */
interface TransactionAuthPolicy {
    suspend fun requiresFace(challenge: AuthChallenge): AppResult<Boolean>
}

class FixedTransactionAuthPolicy(private val highValueMinor: Long) : TransactionAuthPolicy {
    init { require(highValueMinor > 0) }
    override suspend fun requiresFace(challenge: AuthChallenge): AppResult<Boolean> =
        AppResult.Success(challenge.amount.minorUnits >= highValueMinor)
}

class UnavailableTransactionAuthPolicy : TransactionAuthPolicy {
    override suspend fun requiresFace(challenge: AuthChallenge): AppResult<Boolean> = AppResult.Failure(AppError.Unavailable)
}

class TransactionAuthCoordinator(
    private val policy: TransactionAuthPolicy,
    private val security: SecurityGateway
) {
    private val submissionLock = Mutex()
    private var active: AuthChallenge? = null
    var step: AuthStep = AuthStep.REVIEW
        private set

    suspend fun review(challenge: AuthChallenge): AppResult<AuthStep> {
        require(challenge.revision.isNotBlank())
        active = challenge
        step = AuthStep.REVIEW
        return when (val required = policy.requiresFace(challenge)) {
            is AppResult.Failure -> required
            is AppResult.Success -> {
                step = if (required.value || challenge.newDevice) AuthStep.FACE else AuthStep.SMART_OTP
                AppResult.Success(step)
            }
        }
    }

    suspend fun face(proof: String): AppResult<AuthStep> {
        val challenge = active ?: return AppResult.Failure(AppError.Unauthorized)
        if (step != AuthStep.FACE || proof.isBlank()) return AppResult.Failure(AppError.Unauthorized)
        return when (val result = security.verifyFace(challenge.customerId, proof)) {
            is AppResult.Failure -> result
            is AppResult.Success -> { step = AuthStep.SMART_OTP; AppResult.Success(step) }
        }
    }

    suspend fun otp(pin: String, currentRevision: String, submit: suspend (TransactionId) -> AppResult<Unit>): AppResult<AuthStep> = submissionLock.withLock {
        val challenge = active ?: return@withLock AppResult.Failure(AppError.Unauthorized)
        if (step != AuthStep.SMART_OTP) return@withLock AppResult.Failure(AppError.Unauthorized)
        if (challenge.revision != currentRevision) {
            cancel()
            return@withLock AppResult.Failure(AppError.Unauthorized)
        }
        when (val checked = security.verifySmartOtp(challenge.customerId, pin)) {
            is AppResult.Failure -> return@withLock checked
            is AppResult.Success -> Unit
        }
        step = AuthStep.SUBMITTING
        val result = submit(challenge.id)
        step = AuthStep.RESULT
        active = null
        return when (result) {
            is AppResult.Success -> AppResult.Success(step)
            is AppResult.Failure -> result
        }
    }

    fun cancel() { active = null; step = AuthStep.REVIEW }
}
