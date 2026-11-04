package com.mavbank.data.session

import com.mavbank.core.model.Role
import com.mavbank.core.model.UserId
import com.mavbank.core.common.AppResult
import com.mavbank.core.common.AppError
import com.mavbank.domain.session.Session
import com.mavbank.domain.session.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class MutableSessionRepository : SessionRepository {
    private val current = MutableStateFlow<Session?>(null)
    override val session: StateFlow<Session?> = current
    override suspend fun login(email: String, password: String): AppResult<Session> {
        if (password != "demo123456") return AppResult.Failure(AppError.Unauthorized)
        val role = when (email.trim().lowercase()) {
            "customer@mavbank.demo" -> Role.CUSTOMER
            "officer@mavbank.demo" -> Role.OFFICER
            else -> return AppResult.Failure(AppError.Unauthorized)
        }
        val value = Session(UserId(if (role == Role.CUSTOMER) "demo-customer" else "demo-officer"), role, newDevice = true)
        current.value = value
        return AppResult.Success(value)
    }
    override suspend fun trustCurrentDevice(): AppResult<Unit> {
        val value = current.value ?: return AppResult.Failure(AppError.Unauthorized)
        current.value = value.copy(newDevice = false)
        return AppResult.Success(Unit)
    }
    override suspend fun logout() { current.value = null }
}
