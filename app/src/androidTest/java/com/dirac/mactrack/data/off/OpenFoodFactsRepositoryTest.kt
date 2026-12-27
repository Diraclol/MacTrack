package com.dirac.mactrack.data.off

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.food.LabelNote
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun note(nutriments: String, categories: String = "[]"): LabelNote? =
        (lookup("""{"status":1,"product":{"product_name":"X","categories_tags":$categories,"nutriments":$nutriments}}""")
            as OffLookup.Found).food.labelNote

    @Test
    fun labelNoteReadsMissingValuesAndAlcoholFromTheProduct() {
        val macros = """"proteins_100g":10,"carbohydrates_100g":20,"fat_100g":10"""
        assertNull(note("""{"energy-kcal_100g":210,$macros}"""))
        assertEquals(LabelNote.CaloriesDisagree, note("""{"energy-kcal_100g":400,$macros}"""))
        assertEquals(LabelNote.NoCalories, note("{$macros}"))
        assertEquals(LabelNote.NoCalories, note("{}"))
        assertNull(note("""{"energy-kcal_100g":400,"proteins_100g":10,"carbohydrates_100g":20}"""))
        assertNull(note("""{"energy-kcal_100g":400,"alcohol_100g":40,$macros}"""))
        assertNull(note("""{"energy-kcal_100g":400,$macros}""", """["en:beverages","en:alcoholic-beverages"]"""))
    }

    @Test
    fun nameSearchTellsMissingCaloriesFromListedZero() {
        val body = """{"products":[
            {"code":"1","product_name":"Water","nutriments":{"energy-kcal_100g":0}},
            {"code":"2","product_name":"Bar","nutriments":{"proteins_100g":10}},
            {"code":"3","product_name":"Bare"}]}"""
        val hits = runBlocking { OpenFoodFactsRepository { _, _ -> HttpReply(200, body) }.searchByName("bar") }
        assertEquals(listOf(true, false, false), hits.map { it.hasCalories })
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
