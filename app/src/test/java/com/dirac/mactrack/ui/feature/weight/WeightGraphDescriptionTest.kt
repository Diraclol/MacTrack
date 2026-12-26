package com.dirac.mactrack.ui.feature.weight

import com.dirac.mactrack.data.entity.WeightEntry
import com.dirac.mactrack.domain.calc.WeightTrendPoint
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WeightGraphDescriptionTest {
    private fun entry(date: String, kg: Double) = WeightEntry(date = date, weightKg = kg)
    private fun trend(date: String, kg: Double) = WeightTrendPoint(LocalDate.parse(date), kg)

    @Test
    fun describesWeighInsAndTrendSeparately() {
        assertEquals(
            "Weight chart from 2026-12-01 to 2026-12-08. 2 weigh-ins between 70.0 and 80.0 kg. Smoothed trend from 80.0 to 73.7 kg.",
            weightGraphDescription(
                listOf(entry("2026-12-01", 80.0), entry("2026-12-08", 70.0)),
                listOf(trend("2026-12-01", 80.0), trend("2026-12-08", 73.68))
            )
        )
    }

    @Test
    fun describesASingleWeighIn() {
        assertEquals(
            "Weight chart on 2026-12-08. 1 weigh-in at 70.0 kg. Smoothed trend 73.7 kg.",
            weightGraphDescription(listOf(entry("2026-12-08", 70.0)), listOf(trend("2026-12-08", 73.68)))
        )
    }
}
