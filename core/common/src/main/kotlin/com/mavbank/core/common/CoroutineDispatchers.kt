package com.mavbank.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock

interface CoroutineDispatchers {
    val default: CoroutineDispatcher
    val io: CoroutineDispatcher
}

object DefaultCoroutineDispatchers : CoroutineDispatchers {
    override val default = Dispatchers.Default
    override val io = Dispatchers.IO
}

interface AppClock { fun instant(): java.time.Instant }
class SystemAppClock(private val clock: Clock = Clock.systemUTC()) : AppClock {
    override fun instant() = clock.instant()
}
