package com.mavbank.data.session

import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Role
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MutableSessionRepositoryTest {
    @Test fun customerLoginNewDeviceTrustAndLogout() = runBlocking {
        val repository = MutableSessionRepository()
        assertNull(repository.session.value)
        assertTrue(repository.login("customer@mavbank.demo", "wrong") is AppResult.Failure)
        val loggedIn = repository.login("customer@mavbank.demo", "demo123456") as AppResult.Success
        assertEquals(Role.CUSTOMER, loggedIn.value.role)
        assertTrue(repository.session.value!!.newDevice)
        assertTrue(repository.trustCurrentDevice() is AppResult.Success)
        assertFalse(repository.session.value!!.newDevice)
        repository.logout()
        assertNull(repository.session.value)
    }

    @Test fun officerCannotUseCustomerCredentials() = runBlocking {
        val repository = MutableSessionRepository()
        val loggedIn = repository.login("officer@mavbank.demo", "demo123456") as AppResult.Success
        assertEquals(Role.OFFICER, loggedIn.value.role)
        assertTrue(repository.login("unknown@mavbank.demo", "demo123456") is AppResult.Failure)
    }
}
