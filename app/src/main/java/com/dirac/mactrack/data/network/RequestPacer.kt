package com.dirac.mactrack.data.network

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Spaces request admissions using monotonic time. Waiting holds only a coroutine mutex, never a
// thread. A cancelled waiter releases the mutex without consuming a future request slot.
internal class RequestPacer(
    private val intervalMillis: Long,
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    private val pause: suspend (Long) -> Unit = { delay(it) }
) {
    init { require(intervalMillis > 0) }
    private val mutex = Mutex()
    private var lastAdmission: Long? = null

    suspend fun awaitTurn() = mutex.withLock {
        lastAdmission?.let { previous ->
            val remaining = intervalMillis - (nowMillis() - previous)
            if (remaining > 0) pause(remaining)
        }
        currentCoroutineContext().ensureActive()
        lastAdmission = nowMillis()
    }
}
