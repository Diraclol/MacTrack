package com.dirac.mactrack.data.network

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestPacerTest {
    @Test fun firstRequestIsImmediateAndIdleTimeCountsTowardWait() = runBlocking {
        var now = 0L
        val waits = mutableListOf<Long>()
        val pacer = RequestPacer(6_100, { now }) { waits += it; now += it }
        pacer.awaitTurn()
        assertTrue(waits.isEmpty())
        now = 5_000
        pacer.awaitTurn()
        assertEquals(listOf(1_100L), waits)
        now += 20_000
        pacer.awaitTurn()
        assertEquals(listOf(1_100L), waits)
    }

    @Test fun concurrentCallersStayWithinSearchMinuteBudget() = runBlocking {
        var now = 0L
        val admissions = mutableListOf<Long>()
        val pacer = RequestPacer(6_100, { now }) { now += it }
        (0 until 25).map {
            async { pacer.awaitTurn(); admissions += now }
        }.awaitAll()
        assertEquals(25, admissions.size)
        admissions.forEach { start ->
            assertTrue(admissions.count { it >= start && it < start + 60_000 } <= 10)
        }
        assertEquals(6_100L, admissions[1] - admissions[0])
    }

    @Test fun cancelledWaiterDoesNotReserveFutureSlotsOrBlockOthers() = runBlocking {
        var now = 0L
        var waits = 0
        val waiting = CompletableDeferred<Unit>()
        val pacer = RequestPacer(6_100, { now }) { duration ->
            waits++
            if (waits == 1) {
                waiting.complete(Unit)
                awaitCancellation()
            } else now += duration
        }
        pacer.awaitTurn()
        val cancelled = launch(start = CoroutineStart.UNDISPATCHED) { pacer.awaitTurn() }
        waiting.await()
        cancelled.cancelAndJoin()
        pacer.awaitTurn()
        assertEquals(6_100L, now)
    }

    @Test fun separateEndpointBudgetsDoNotDelayEachOther() = runBlocking {
        var now = 0L
        val search = RequestPacer(6_100, { now }) { now += it }
        val product = RequestPacer(4_100, { now }) { now += it }
        search.awaitTurn()
        product.awaitTurn()
        assertEquals(0L, now)
        product.awaitTurn()
        assertEquals(4_100L, now)
        search.awaitTurn()
        assertEquals(6_100L, now)
    }
}
