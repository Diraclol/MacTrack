package com.dirac.mactrack.ui.feature.today

import com.dirac.mactrack.data.entity.MealEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopyToDateTest {
    private val day = LocalDate.of(2026, 12, 25)

    // Every column has its own value, so changing any one of them by accident fails the test.
    private val oats = MealEntry(
        id = "oats", date = "2026-12-25", timeMinutes = 487, foodName = "Oats", amount = 1.5,
        quantity = 60.0, unit = "g", calories = 227.1, proteinG = 7.9, carbG = 38.7, fatG = 4.05,
        fiberG = 6.1, sugarG = 0.6, satFatG = 0.7, sodiumMg = 3.3, potassiumMg = 217.2,
        cholesterolMg = 0.1, caffeineMg = 0.2, createdAt = 1111, sourceType = "cnf",
        sourceId = "1234", unitLabel = "1/2 cup", updatedAt = 2222
    )
    private val milk = oats.copy(id = "milk", foodName = "Milk", timeMinutes = 480)
    private val lateBreakfast = oats.copy(id = "late", timeMinutes = 540)
    private val otherDay = oats.copy(id = "other", date = "2026-12-24")
    private val entries = listOf(milk, oats, lateBreakfast, otherDay)

    @Test
    fun aDayCopyTakesEveryEntryOfThatDayOnly() {
        assertEquals(FoodLogCopySource(day, listOf(milk, oats, lateBreakfast)), copySource(entries, day, null))
    }

    @Test
    fun anHourCopyTakesOnlyThatHour() {
        assertEquals(listOf(milk, oats), copySource(entries, day, 8).entries)
        assertEquals(listOf(lateBreakfast), copySource(entries, day, 9).entries)
        assertEquals(emptyList<MealEntry>(), copySource(entries, day, 10).entries)
    }

    @Test
    fun copiesKeepTheSnapshotAndTimeButGetNewIdsDateAndTimestamps() {
        val target = LocalDate.of(2027, 1, 2)
        val sources = listOf(milk, oats)
        val copies = copiesFor(sources, target, hour = null, now = 9999)

        val expected = sources.map { it.copy(date = "2027-01-02", createdAt = 9999, updatedAt = 9999) }
        assertEquals(expected, copies.zip(sources) { copy, source -> copy.copy(id = source.id) })
        assertEquals(4, (copies + sources).map { it.id }.toSet().size)
    }

    @Test
    fun pastingAtAnHourStillMovesTheCopiesThere() {
        assertEquals(listOf(720, 720), copiesFor(listOf(milk, oats), day, hour = 12, now = 1).map { it.timeMinutes })
    }

    @Test
    fun onlyTheSourceDateCannotBePicked() {
        for (source in listOf(day, LocalDate.of(1969, 12, 31))) {
            val dates = DatesExcept(source)
            val start = source.toEpochDay() * 86_400_000L
            assertFalse(dates.isSelectableDate(start))
            assertFalse(dates.isSelectableDate(start + 86_399_999L))
            assertTrue(dates.isSelectableDate(start - 86_400_000L))
            assertTrue(dates.isSelectableDate(start + 86_400_000L))
        }
    }
}
