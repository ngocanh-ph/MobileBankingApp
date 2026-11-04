package com.mavbank.data.security

import com.mavbank.core.common.AppResult
import com.mavbank.core.model.FaceEnrollmentStatus
import com.mavbank.core.model.UserId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DemoSecurityGatewayTest {
    private val customer = UserId("demo-customer")
    private val officer = UserId("demo-officer")

    @Test fun officerRequestAllowsCustomerEnrollmentWithoutChangingIdentity() = runBlocking {
        val gateway = DemoSecurityGateway()
        val identityBefore = (gateway.identity(customer) as AppResult.Success).value
        assertTrue(gateway.requestEnrollment(officer, customer) is AppResult.Success)
        assertEquals(FaceEnrollmentStatus.PENDING, (gateway.faceStatus(customer) as AppResult.Success).value.status)
        assertEquals(identityBefore, (gateway.identity(customer) as AppResult.Success).value)
        assertTrue(gateway.completeSelfEnrollment(customer, "capture") is AppResult.Success)
        assertEquals(FaceEnrollmentStatus.ENROLLED, (gateway.faceStatus(customer) as AppResult.Success).value.status)
    }

    @Test fun counterScanRequiresOfficerPermission() = runBlocking {
        val gateway = DemoSecurityGateway()
        assertEquals(false, (gateway.canScanAtCounter(officer, customer) as AppResult.Success).value)
        assertTrue(gateway.completeCounterEnrollment(officer, customer, "capture") is AppResult.Failure)
        assertTrue(gateway.requestEnrollment(officer, customer) is AppResult.Success)
        assertEquals(true, (gateway.canScanAtCounter(officer, customer) as AppResult.Success).value)
        assertTrue(gateway.completeCounterEnrollment(officer, customer, "capture") is AppResult.Success)
        assertTrue(gateway.completeCounterEnrollment(officer, customer, "capture") is AppResult.Failure)
    }
}
