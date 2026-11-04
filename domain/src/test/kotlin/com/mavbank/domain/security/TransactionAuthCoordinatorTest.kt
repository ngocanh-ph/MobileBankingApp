package com.mavbank.domain.security

import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Money
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.BiometricEnrollmentSummary
import com.mavbank.domain.banking.IdentityProfile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class TransactionAuthCoordinatorTest {
    private val customer = UserId("customer")
    private val gateway = object : SecurityGateway {
        var pin = "123456"
        override suspend fun settings(customerId: UserId) = AppResult.Success(SecuritySettings(true, true))
        override suspend fun setupSmartOtp(customerId: UserId, pin: String) = AppResult.Success(Unit)
        override suspend fun verifySmartOtp(customerId: UserId, pin: String): AppResult<Unit> =
            if (pin == this.pin) AppResult.Success(Unit) else AppResult.Failure(AppError.Unauthorized)
        override suspend fun identity(customerId: UserId): AppResult<IdentityProfile> = AppResult.Failure(AppError.Unavailable)
        override suspend fun faceStatus(customerId: UserId): AppResult<BiometricEnrollmentSummary> = AppResult.Failure(AppError.Unavailable)
        override suspend fun beginSelfEnrollment(customerId: UserId) = AppResult.Success(Unit)
        override suspend fun completeSelfEnrollment(customerId: UserId, captureProof: String) = AppResult.Success(Unit)
        override suspend fun requestEnrollment(officerId: UserId, customerId: UserId) = AppResult.Success(Unit)
        override suspend fun canScanAtCounter(officerId: UserId, customerId: UserId) = AppResult.Success(false)
        override suspend fun completeCounterEnrollment(officerId: UserId, customerId: UserId, captureProof: String) = AppResult.Success(Unit)
        override suspend fun verifyFace(customerId: UserId, captureProof: String): AppResult<Unit> =
            if (captureProof == "valid") AppResult.Success(Unit) else AppResult.Failure(AppError.Unauthorized)
    }
    private fun challenge(amount: Long, newDevice: Boolean = false) =
        AuthChallenge(TransactionId("tx"), customer, Money(amount), newDevice, "draft-v1")

    @Test fun ordinaryTransactionGoesFromReviewToOtpToResultOnce() = runBlocking {
        val coordinator = TransactionAuthCoordinator(FixedTransactionAuthPolicy(10_000), gateway)
        assertEquals(AuthStep.SMART_OTP, (coordinator.review(challenge(1_000)) as AppResult.Success).value)
        var submissions = 0
        assertTrue(coordinator.otp("123456", "draft-v1") { submissions++; AppResult.Success(Unit) } is AppResult.Success)
        assertEquals(1, submissions)
        assertTrue(coordinator.otp("123456", "draft-v1") { submissions++; AppResult.Success(Unit) } is AppResult.Failure)
        assertEquals(1, submissions)
    }

    @Test fun highValueAndNewDeviceRequireFaceBeforeOtp() = runBlocking {
        for (challenge in listOf(challenge(10_000), challenge(1_000, true))) {
            val coordinator = TransactionAuthCoordinator(FixedTransactionAuthPolicy(10_000), gateway)
            assertEquals(AuthStep.FACE, (coordinator.review(challenge) as AppResult.Success).value)
            assertTrue(coordinator.otp("123456", "draft-v1") { AppResult.Success(Unit) } is AppResult.Failure)
            assertTrue(coordinator.face("wrong") is AppResult.Failure)
            assertEquals(AuthStep.SMART_OTP, (coordinator.face("valid") as AppResult.Success).value)
            assertTrue(coordinator.otp("123456", "draft-v2") { AppResult.Success(Unit) } is AppResult.Failure)
            assertEquals(AuthStep.REVIEW, coordinator.step)
        }
    }
}
