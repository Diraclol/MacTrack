package com.dirac.mactrack.domain.calc

import com.dirac.mactrack.data.entity.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeightTrendTest {
    private val today = LocalDate.of(2026, 12, 25)

    private fun entry(date: String, kg: Double, createdAt: Long = 0, id: String = "$date-$kg") =
        WeightEntry(id = id, date = date, weightKg = kg, createdAt = createdAt)

    @Test
    fun irregularGapsAreWeightedByElapsedDays() {
        val trend = weightTrend(
            listOf(entry("2026-12-01", 80.0), entry("2026-12-02", 81.0), entry("2026-12-16", 78.0)),
            today
        )
        // One day closes 13.3122% of the gap, fourteen days close 86.4665%.
        assertEquals(listOf("2026-12-01", "2026-12-02", "2026-12-16"), trend.map { it.date.toString() })
        assertEquals(80.0, trend[0].trendKg, 0.0)
        assertEquals(80.133122, trend[1].trendKg, 1e-5)
        assertEquals(78.288687, trend[2].trendKg, 1e-5)
    }

    @Test
    fun changingTheRangeKeepsTheTrendOnEachDate() {
        val all = weightTrend(
            listOf(entry("2026-01-10", 90.0), entry("2026-12-10", 80.0), entry("2026-12-12", 78.0), entry("2026-12-20", 79.0)),
            today
        )
        val cut = all.since(LocalDate.of(2026, 12, 12))
        assertEquals(all.takeLast(2), cut)
        // The first visible point carries earlier history instead of restarting at its own weight.
        assertTrue(cut.first().trendKg > 79.0)
        assertEquals(all, all.since(null))
        assertTrue(all.since(today).isEmpty())
    }

    @Test
    fun singleEntryIsItsOwnTrend() {
        assertEquals(
            listOf(WeightTrendPoint(today, 74.2)),
            weightTrend(listOf(entry("2026-12-25", 74.2)), today)
        )
        assertTrue(weightTrend(emptyList(), today).isEmpty())
    }

    @Test
    fun invalidAndFutureEntriesDoNotAffectTheTrend() {
        val valid = listOf(entry("2026-12-10", 80.0), entry("2026-12-20", 79.0))
        val excluded = listOf(
            entry("2026-12-01", 19.99),
            entry("2026-12-12", 500.01),
            entry("2026-12-13", Double.NaN),
            entry("2026-02-30", 75.0),
            entry("2026-12-26", 60.0),
            // Saved later on a valid date, but still must not replace the valid weigh-in.
            entry("2026-12-20", 790.0, createdAt = 99)
        )
        assertEquals(weightTrend(valid, today), weightTrend(excluded + valid, today))
        assertTrue(weightTrend(excluded, today).isEmpty())
    }

    @Test
    fun latestSavedWeighInWinsOnADuplicateDateInAnyOrder() {
        val rows = listOf(
            entry("2026-12-10", 80.0, createdAt = 1),
            entry("2026-12-20", 70.0, createdAt = 3, id = "b"),
            entry("2026-12-20", 75.0, createdAt = 2, id = "c"),
            entry("2026-12-20", 72.0, createdAt = 3, id = "a")
        )
        val expected = weightTrend(listOf(rows[0], rows[1]), today)
        assertEquals(expected, weightTrend(rows, today))
        assertEquals(expected, weightTrend(rows.reversed(), today))
    }
}
