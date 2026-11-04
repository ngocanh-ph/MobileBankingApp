package com.mavbank.data.security

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.UserId
import com.mavbank.data.FirebaseBankData
import com.mavbank.domain.banking.BiometricEnrollmentSummary
import com.mavbank.domain.banking.IdentityProfile
import com.mavbank.domain.security.SecurityGateway
import com.mavbank.domain.security.SecuritySettings

/** Enrollment and verification require a trusted capture/verification endpoint. */
class FirebaseSecurityGateway(private val bank: FirebaseBankData) : SecurityGateway {
    override suspend fun settings(customerId: UserId): AppResult<SecuritySettings> = AppResult.Failure(AppError.Unavailable)
    override suspend fun setupSmartOtp(customerId: UserId, pin: String): AppResult<Unit> = AppResult.Failure(AppError.Unavailable)
    override suspend fun verifySmartOtp(customerId: UserId, pin: String): AppResult<Unit> = AppResult.Failure(AppError.Unavailable)
    override suspend fun identity(customerId: UserId): AppResult<IdentityProfile> = bank.getIdentity(customerId)
    override suspend fun faceStatus(customerId: UserId): AppResult<BiometricEnrollmentSummary> = bank.getSummary(customerId)
    override suspend fun beginSelfEnrollment(customerId: UserId): AppResult<Unit> = AppResult.Failure(AppError.Unavailable)
    override suspend fun completeSelfEnrollment(customerId: UserId, captureProof: String): AppResult<Unit> = AppResult.Failure(AppError.Unavailable)
    override suspend fun requestEnrollment(officerId: UserId, customerId: UserId): AppResult<Unit> = when (val result = bank.createRequest(customerId, officerId)) {
        is AppResult.Success -> AppResult.Success(Unit)
        is AppResult.Failure -> result
    }
    override suspend fun canScanAtCounter(officerId: UserId, customerId: UserId): AppResult<Boolean> = AppResult.Failure(AppError.Unavailable)
    override suspend fun completeCounterEnrollment(officerId: UserId, customerId: UserId, captureProof: String): AppResult<Unit> = AppResult.Failure(AppError.Unavailable)
    override suspend fun verifyFace(customerId: UserId, captureProof: String): AppResult<Unit> = AppResult.Failure(AppError.Unavailable)
}
