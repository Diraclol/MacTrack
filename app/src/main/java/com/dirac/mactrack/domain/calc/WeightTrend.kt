package com.dirac.mactrack.domain.calc

import com.dirac.mactrack.data.entity.WeightEntry
import java.time.LocalDate
import kotlin.math.exp

// How slowly the trend follows the scale: after 7 days it has closed about 63% of the gap.
private const val TREND_TIME_CONSTANT_DAYS = 7.0

data class WeightTrendPoint(val date: LocalDate, val trendKg: Double)

// Exponential moving average of the usable weigh-ins, one point per weigh-in date, oldest first.
// Each step is weighted by the days since the previous weigh-in, so a long gap moves the trend
// further than a short one. Pass the full history and cut the result to a date range afterwards;
// cutting the entries first would change the trend on the remaining dates.
fun weightTrend(entries: List<WeightEntry>, today: LocalDate): List<WeightTrendPoint> {
    // Logging keeps one weigh-in per date, but a restored backup can add more. The most recently
    // saved one counts; the id only settles exact ties so the row order never matters.
    val daily = entries
        .filter { it.isUsableOn(today) }
        .sortedWith(compareBy({ it.createdAt }, { it.id }))
        .associate { LocalDate.parse(it.date) to it.weightKg }
        .toSortedMap()

    val points = mutableListOf<WeightTrendPoint>()
    for ((date, weightKg) in daily) {
        val previous = points.lastOrNull()
        val trendKg = if (previous == null) {
            weightKg
        } else {
            val days = date.toEpochDay() - previous.date.toEpochDay()
            previous.trendKg + (weightKg - previous.trendKg) * (1 - exp(-days / TREND_TIME_CONSTANT_DAYS))
        }
        points += WeightTrendPoint(date, trendKg)
    }
    return points
}

// The part of an already computed trend on or after the cutoff. A null cutoff keeps everything.
fun List<WeightTrendPoint>.since(cutoff: LocalDate?): List<WeightTrendPoint> =
    if (cutoff == null) this else filter { it.date >= cutoff }
