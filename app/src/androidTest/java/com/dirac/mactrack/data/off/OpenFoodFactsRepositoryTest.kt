package com.dirac.mactrack.data.off

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenFoodFactsRepositoryTest {
    private fun lookup(body: String): OffLookup =
        runBlocking { OpenFoodFactsRepository { _, _ -> HttpReply(200, body) }.lookup("3017620422003") }

    @Test
    fun aListedProductIsFound() {
        val result = lookup(
            """{"status":1,"product":{"product_name":"Spread","nutriments":{"energy-kcal_100g":539,
                "proteins_100g":6.3,"carbohydrates_100g":57.5,"fat_100g":30.9}}}"""
        ) as OffLookup.Found
        assertEquals("Spread", result.food.name)
        assertEquals(5.39, result.food.units.first { it.label == "g" }.per.kcal, 1e-9)
    }

    @Test
    fun statusZeroIsNotFound() {
        assertEquals(OffLookup.NotFound, lookup("""{"status":0,"status_verbose":"no code or invalid code"}"""))
    }

    @Test
    fun aReplyThatIsNotProductDataIsUnavailable() {
        assertEquals(OffLookup.Unavailable, lookup("<html>Sign in to Wi-Fi</html>"))
        assertEquals(OffLookup.Unavailable, lookup("{}"))
        assertEquals(OffLookup.Unavailable, lookup("""{"status":1}"""))
    }
}
