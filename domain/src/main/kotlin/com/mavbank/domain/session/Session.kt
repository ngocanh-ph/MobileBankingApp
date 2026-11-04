package com.mavbank.domain.session

import com.mavbank.core.model.Role
import com.mavbank.core.model.UserId
import com.mavbank.core.common.AppResult
import kotlinx.coroutines.flow.StateFlow

data class Session(val userId: UserId, val role: Role, val newDevice: Boolean = false)
interface SessionRepository {
    val session: StateFlow<Session?>
    suspend fun login(email: String, password: String): AppResult<Session>
    suspend fun trustCurrentDevice(): AppResult<Unit>
    suspend fun logout()
}
