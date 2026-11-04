package com.mavbank.domain.security

import com.mavbank.core.common.AppResult
import com.mavbank.core.model.FaceEnrollmentStatus
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.BiometricEnrollmentSummary
import com.mavbank.domain.banking.IdentityProfile

data class SecuritySettings(val smartOtpEnabled: Boolean, val deviceTrusted: Boolean)

/** Only a status and an opaque, short-lived capture proof may cross this boundary. */
interface SecurityGateway {
    suspend fun settings(customerId: UserId): AppResult<SecuritySettings>
    suspend fun setupSmartOtp(customerId: UserId, pin: String): AppResult<Unit>
    suspend fun verifySmartOtp(customerId: UserId, pin: String): AppResult<Unit>
    suspend fun identity(customerId: UserId): AppResult<IdentityProfile>
    suspend fun faceStatus(customerId: UserId): AppResult<BiometricEnrollmentSummary>
    suspend fun beginSelfEnrollment(customerId: UserId): AppResult<Unit>
    suspend fun completeSelfEnrollment(customerId: UserId, captureProof: String): AppResult<Unit>
    suspend fun requestEnrollment(officerId: UserId, customerId: UserId): AppResult<Unit>
    suspend fun canScanAtCounter(officerId: UserId, customerId: UserId): AppResult<Boolean>
    suspend fun completeCounterEnrollment(officerId: UserId, customerId: UserId, captureProof: String): AppResult<Unit>
    suspend fun verifyFace(customerId: UserId, captureProof: String): AppResult<Unit>
}

class SecurityService(private val gateway: SecurityGateway) {
    suspend fun setupOtp(customerId: UserId, pin: String, confirmation: String): AppResult<Unit> {
        if (!pin.matches(Regex("[0-9]{6}")) || pin != confirmation || pin.toSet().size == 1)
            return AppResult.Failure(com.mavbank.core.common.AppError.Unknown("PIN phải gồm 6 chữ số và hai lần nhập phải khớp"))
        return gateway.setupSmartOtp(customerId, pin)
    }

    suspend fun startEnrollment(customerId: UserId): AppResult<Unit> {
        val status = when (val result = gateway.faceStatus(customerId)) {
            is AppResult.Success -> result.value.status
            is AppResult.Failure -> return result
        }
        if (status !in setOf(FaceEnrollmentStatus.NOT_ENROLLED, FaceEnrollmentStatus.PENDING, FaceEnrollmentStatus.RE_ENROLL_REQUIRED))
            return AppResult.Failure(com.mavbank.core.common.AppError.Unauthorized)
        return gateway.beginSelfEnrollment(customerId)
    }

    suspend fun counterScan(officerId: UserId, customerId: UserId, proof: String): AppResult<Unit> {
        if (proof.isBlank()) return AppResult.Failure(com.mavbank.core.common.AppError.Unauthorized)
        return when (val allowed = gateway.canScanAtCounter(officerId, customerId)) {
            is AppResult.Failure -> allowed
            is AppResult.Success -> if (allowed.value) gateway.completeCounterEnrollment(officerId, customerId, proof)
                else AppResult.Failure(com.mavbank.core.common.AppError.Unauthorized)
        }
    }
}
