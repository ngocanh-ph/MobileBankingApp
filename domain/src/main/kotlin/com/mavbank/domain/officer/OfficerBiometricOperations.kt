package com.mavbank.domain.officer

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Role
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.BiometricEnrollmentSummary
import com.mavbank.domain.security.SecurityGateway
import com.mavbank.domain.security.SecurityService
import com.mavbank.domain.session.SessionRepository

/** Exposes summary and enrollment commands, never face material. */
class OfficerBiometricOperations(private val sessions: SessionRepository, private val gateway: SecurityGateway) {
    private fun officerId(): UserId? = sessions.session.value?.takeIf { it.role == Role.OFFICER }?.userId
    suspend fun status(customerId: UserId): AppResult<BiometricEnrollmentSummary> =
        if (officerId() == null) AppResult.Failure(AppError.Unauthorized) else gateway.faceStatus(customerId)
    suspend fun request(customerId: UserId): AppResult<Unit> = officerId()?.let { gateway.requestEnrollment(it, customerId) }
        ?: AppResult.Failure(AppError.Unauthorized)
    suspend fun counterScan(customerId: UserId, opaqueProof: String): AppResult<Unit> = officerId()?.let {
        SecurityService(gateway).counterScan(it, customerId, opaqueProof)
    } ?: AppResult.Failure(AppError.Unauthorized)
}
