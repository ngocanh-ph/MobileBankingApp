package com.mavbank.core.navigation

import com.mavbank.core.model.Role
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleGuardTest {
    @Test fun customerCannotOpenOfficerRoute() {
        assertFalse(canOpen(RootRoute.OFFICER, Role.CUSTOMER))
        assertTrue(canOpen(RootRoute.CUSTOMER, Role.CUSTOMER))
    }

    @Test fun officerCannotOpenCustomerRoute() {
        assertFalse(canOpen(RootRoute.CUSTOMER, Role.OFFICER))
        assertTrue(canOpen(RootRoute.OFFICER, Role.OFFICER))
    }

    @Test fun unauthenticatedUserOnlyOpensEntry() {
        assertFalse(canOpen(RootRoute.CUSTOMER, null))
        assertFalse(canOpen(RootRoute.OFFICER, null))
        assertTrue(canOpen(RootRoute.ENTRY, null))
    }

    @Test fun securityRoutesStayWithinTheirRole() {
        for (route in listOf(RootRoute.NEW_DEVICE, RootRoute.SECURITY, RootRoute.SMART_OTP_SETUP,
            RootRoute.FACE_STATUS, RootRoute.FACE_PENDING, RootRoute.FACE_ENROLL)) {
            assertTrue(canOpen(route, Role.CUSTOMER))
            assertFalse(canOpen(route, Role.OFFICER))
            assertFalse(canOpen(route, null))
        }
        assertTrue(canOpen(RootRoute.OFFICER_BIOMETRICS, Role.OFFICER))
        assertFalse(canOpen(RootRoute.OFFICER_BIOMETRICS, Role.CUSTOMER))
    }
}
