package com.mavbank.data.security

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.FaceEnrollmentStatus
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.BiometricEnrollmentSummary
import com.mavbank.domain.banking.IdentityProfile
import com.mavbank.domain.banking.IdentityStatus
import com.mavbank.domain.security.SecurityGateway
import com.mavbank.domain.security.SecuritySettings
import com.mavbank.data.officer.DemoOfficerRepository

class DemoSecurityGateway(private val officers: DemoOfficerRepository? = null) : SecurityGateway {
    private val customer = UserId("demo-customer")
    private val officer = UserId("demo-officer")
    private var pin: String? = null
    private val statuses = mutableMapOf(customer to FaceEnrollmentStatus.NOT_ENROLLED)
    private val counterAllowed = mutableSetOf<UserId>()
    private fun exists(id: UserId) = id == customer || officers?.exists(id) == true
    private fun status(id: UserId) = statuses[id] ?: FaceEnrollmentStatus.NOT_ENROLLED

    override suspend fun settings(customerId: UserId): AppResult<SecuritySettings> =
        if (customerId == customer) AppResult.Success(SecuritySettings(pin != null, true)) else AppResult.Failure(AppError.Unauthorized)
    override suspend fun setupSmartOtp(customerId: UserId, pin: String): AppResult<Unit> {
        if (customerId != customer) return AppResult.Failure(AppError.Unauthorized)
        this.pin = pin
        return AppResult.Success(Unit)
    }
    override suspend fun verifySmartOtp(customerId: UserId, pin: String): AppResult<Unit> =
        if (customerId == customer && this.pin != null && this.pin == pin) AppResult.Success(Unit)
        else AppResult.Failure(AppError.Unauthorized)
    override suspend fun identity(customerId: UserId): AppResult<IdentityProfile> =
        if (customerId == customer) AppResult.Success(IdentityProfile(customer, IdentityStatus.VERIFIED, null)) else AppResult.Failure(AppError.Unauthorized)
    override suspend fun faceStatus(customerId: UserId): AppResult<BiometricEnrollmentSummary> =
        if (exists(customerId)) AppResult.Success(BiometricEnrollmentSummary(customerId, status(customerId), null, null)) else AppResult.Failure(AppError.Unauthorized)
    override suspend fun beginSelfEnrollment(customerId: UserId): AppResult<Unit> {
        if (!exists(customerId) || status(customerId) == FaceEnrollmentStatus.ENROLLED) return AppResult.Failure(AppError.Unauthorized)
        statuses[customerId] = FaceEnrollmentStatus.PENDING
        return AppResult.Success(Unit)
    }
    override suspend fun completeSelfEnrollment(customerId: UserId, captureProof: String): AppResult<Unit> {
        if (!exists(customerId) || status(customerId) != FaceEnrollmentStatus.PENDING || captureProof.isBlank()) return AppResult.Failure(AppError.Unauthorized)
        statuses[customerId] = FaceEnrollmentStatus.ENROLLED
        return AppResult.Success(Unit)
    }
    override suspend fun requestEnrollment(officerId: UserId, customerId: UserId): AppResult<Unit> {
        if (officerId != officer || !exists(customerId) || status(customerId) == FaceEnrollmentStatus.ENROLLED) return AppResult.Failure(AppError.Unauthorized)
        statuses[customerId] = FaceEnrollmentStatus.PENDING
        counterAllowed.add(customerId)
        return AppResult.Success(Unit)
    }
    override suspend fun canScanAtCounter(officerId: UserId, customerId: UserId): AppResult<Boolean> =
        if (officerId == officer && exists(customerId)) AppResult.Success(customerId in counterAllowed && status(customerId) == FaceEnrollmentStatus.PENDING)
        else AppResult.Failure(AppError.Unauthorized)
    override suspend fun completeCounterEnrollment(officerId: UserId, customerId: UserId, captureProof: String): AppResult<Unit> {
        if (officerId != officer || !exists(customerId) || customerId !in counterAllowed || status(customerId) != FaceEnrollmentStatus.PENDING || captureProof.isBlank()) return AppResult.Failure(AppError.Unauthorized)
        statuses[customerId] = FaceEnrollmentStatus.ENROLLED
        counterAllowed.remove(customerId)
        return AppResult.Success(Unit)
    }
    override suspend fun verifyFace(customerId: UserId, captureProof: String): AppResult<Unit> =
        if (customerId == customer && status(customerId) == FaceEnrollmentStatus.ENROLLED && captureProof.isNotBlank()) AppResult.Success(Unit)
        else AppResult.Failure(AppError.Unauthorized)
}
