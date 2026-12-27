package com.dirac.mactrack.data.off

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

// org.json is only a stub in JVM tests, so replies with a JSON body are covered by
// OpenFoodFactsRepositoryTest in androidTest. The decision itself is covered here.
class OffLookupTest {
    private fun lookup(barcode: String = "7613034999887", get: () -> HttpReply): OffLookup =
        runBlocking { OpenFoodFactsRepository { _, _ -> get() }.lookup(barcode) }

    @Test
    fun bothUnknownBarcodeSignalsMeanNotFound() {
        assertEquals(OffAnswer.Unknown, offAnswer(404, null))
        assertEquals(OffAnswer.Unknown, offAnswer(200, 0))
        assertEquals(OffLookup.NotFound, lookup { HttpReply(404, null) })
    }

    @Test
    fun aProductNeedsBothA200AndStatusOne() {
        assertEquals(OffAnswer.Product, offAnswer(200, 1))
        assertEquals(OffAnswer.Failed, offAnswer(200, -1))
        assertEquals(OffAnswer.Failed, offAnswer(200, null))
        assertEquals(OffAnswer.Failed, offAnswer(503, 1))
    }

    @Test
    fun serverErrorsAreUnavailable() {
        for (code in listOf(302, 403, 429, 500, 503)) {
            assertEquals("HTTP $code", OffLookup.Unavailable, lookup { HttpReply(code, null) })
        }
    }

    @Test
    fun noConnectionAndTimeoutAreUnavailable() {
        assertEquals(OffLookup.Unavailable, lookup { throw IOException("offline") })
        assertEquals(OffLookup.Unavailable, lookup { throw SocketTimeoutException() })
    }

    @Test
    fun aCodeWithoutDigitsIsNotFoundAndNeverRequested() {
        assertEquals(OffLookup.NotFound, lookup("abc") { error("should not be requested") })
    }

    @Test
    fun cancellationIsNotReportedAsAFailedLookup() {
        assertThrows(CancellationException::class.java) { lookup { throw CancellationException() } }
        assertThrows(CancellationException::class.java) {
            runBlocking { OpenFoodFactsRepository { _, _ -> throw CancellationException() }.searchByName("yogurt") }
        }
    }

    @Test
    fun nameSearchStaysEmptyWhenOffline() {
        val repository = OpenFoodFactsRepository { _, _ -> throw IOException("offline") }
        assertEquals(emptyList<OffProduct>(), runBlocking { repository.searchByName("yogurt") })
    }
}
