package com.mavbank.core.testing

import com.mavbank.core.common.AppClock
import com.mavbank.core.common.CoroutineDispatchers
import kotlinx.coroutines.CoroutineDispatcher
import java.time.Instant

class FakeClock(var now: Instant = Instant.EPOCH) : AppClock { override fun instant() = now }
class TestCoroutineDispatchers(private val dispatcher: CoroutineDispatcher) : CoroutineDispatchers {
    override val default = dispatcher
    override val io = dispatcher
}
