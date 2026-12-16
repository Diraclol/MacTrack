package com.dirac.mactrack.ui.feature.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Base64
import android.net.Uri
import android.util.Log
import java.io.ByteArrayOutputStream
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.ai.AssistantTools
import com.dirac.mactrack.data.ai.AssistantToolRunner
import com.dirac.mactrack.data.ai.AiToolCall
import com.dirac.mactrack.data.ai.AiClient
import com.dirac.mactrack.data.ai.AiSettingsStore
import com.dirac.mactrack.data.ai.ImageEncoder
import com.dirac.mactrack.data.ai.MacroParser
import com.dirac.mactrack.data.ai.recipe.IngredientResolver
import com.dirac.mactrack.data.ai.recipe.RecipeMealBuilder
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.ui.theme.MacTrackTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import org.json.JSONObject
import kotlin.math.abs

// Opt-in: provide ai4LiveKeyFile pointing to a temporary file inside the target app cache.
// Uses real Gemini calls; normal test runs skip this class. Never embed a key in test arguments.
@RunWith(AndroidJUnit4::class)
class AiRecipeLiveTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var database: AppDatabase
    private lateinit var settings: AiSettingsStore
    private lateinit var testContext: Context
    private lateinit var vm: AiViewModel
    private val dateStore = LogDateStore().apply { set(java.time.LocalDate.of(2026, 12, 15)) }
    private val executedTools = mutableListOf<String>()
    private var scenario: ActivityScenario<ComponentActivity>? = null

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val keyFileName = InstrumentationRegistry.getArguments().getString("ai4LiveKeyFile")
        assumeTrue("Live Gemini tests require an explicit temporary key file", keyFileName != null)
        val keyFile = File(context.cacheDir, keyFileName!!)
        require(keyFile.canonicalFile.parentFile == context.cacheDir.canonicalFile)
        val key = keyFile.readText().trim()
        testContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                super.getSharedPreferences("ai4_live_test_$name", mode)
        }
        settings = AiSettingsStore(testContext)
        settings.setModel("gemini-3.5-flash-lite")
        settings.setApiKey(key)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val foods = FoodRepository(database.foodItemDao())
        runBlocking {
            database.goalDao().upsert(Goal(calorieGoal = 2000.0, proteinGoalG = 100.0, carbGoalG = 250.0,
                fatGoalG = 60.0, createdAt = dateStore.current().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()))
            database.mealEntryDao().insert(MealEntry(date = dateStore.current().toString(), timeMinutes = 480,
                foodName = "Private fixture", amount = 1.0, calories = 300.0, proteinG = 20.0, carbG = 30.0, fatG = 10.0))
            foods.addFood(FoodItem(id = "egg", name = "egg", calories = 143.0, proteinG = 12.6,
                carbG = 0.7, fatG = 9.5, servingSize = 100.0, servingUnit = "g"))
            foods.addFood(FoodItem(id = "chicken", name = "chicken breast", calories = 165.0, proteinG = 31.0,
                carbG = 0.0, fatG = 3.6, servingSize = 100.0, servingUnit = "g"))
            foods.addFood(FoodItem(id = "rice", name = "white rice", calories = 130.0, proteinG = 2.7,
                carbG = 28.0, fatG = 0.3, servingSize = 100.0, servingUnit = "g"))
        }
        val builder = RecipeMealBuilder(IngredientResolver(foods, CnfRepository(context), OpenFoodFactsRepository()),
            RecipeRepository(database.recipeDao()), MealTemplateRepository(database.mealTemplateDao()))
        val realTools = AssistantTools(foods, CnfRepository(context), OpenFoodFactsRepository(),
            GoalRepository(database.goalDao()), MealEntryRepository(database.mealEntryDao()), dateStore)
        val recordedTools = object : AssistantToolRunner {
            override val definitions = realTools.definitions
            override suspend fun execute(call: AiToolCall): String {
                executedTools += call.name
                return realTools.execute(call)
            }
        }
        scenario = ActivityScenario.launch(ComponentActivity::class.java).also { launched ->
            launched.onActivity { activity ->
                activity.setContent {
                    vm = viewModel<AiViewModel> {
                        AiViewModel(AiClient(), settings, MealEntryRepository(database.mealEntryDao()), dateStore, builder, recordedTools)
                    }
                    MacTrackTheme { AiScreen(onOpenSettings = {}) }
                }
            }
        }
    }

    @After fun cleanup() {
        scenario?.close()
        if (::database.isInitialized) database.close()
        if (::settings.isInitialized) {
            settings.clearApiKey()
            testContext.getSharedPreferences("ai_settings", Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test fun liveRecipePreviewAndSave() = verifyLiveBuild("recipe")
    @Test fun liveMealPreviewAndSave() = verifyLiveBuild("meal")

    @Test fun liveDailyContextAndFoodLookup() {
        compose.onNodeWithText("Ask about food or macros…").performTextInput(
            "Use your tools to check my remaining calories for the selected day and search my saved foods for egg. " +
                "Tell me the remaining calories and the saved egg calories per 100 g. Do not estimate or log anything."
        )
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitUntil(timeoutMillis = 120_000) {
            vm.messages.value.any { it.role == "assistant" && it.text.isNotBlank() } && !vm.isStreaming.value
        }
        val reply = vm.messages.value.last()
        assertFalse("Live tool request failed: ${reply.text}", reply.error)
        assertTrue(executedTools.contains("get_daily_context"))
        assertTrue(executedTools.contains("search_foods"))
        assertTrue(reply.text.replace(",", "").contains("1700"))
        assertTrue(reply.text.contains("143"))
        runBlocking {
            assertEquals(1, database.mealEntryDao().getAllOnce().size)
            assertTrue(database.recipeDao().getAllRecipesOnce().isEmpty())
            assertTrue(database.mealTemplateDao().getAllTemplatesOnce().isEmpty())
        }
    }

    @Test fun liveMenuCuttingAdvice() = verifyMenuAdvice("Cutting")
    @Test fun liveMenuBulkingAdvice() = verifyMenuAdvice("Bulking")

    // Opt-in diagnostic: photo and reference are private cache files supplied separately.
    // Reference nutrition is never included in the model request.
    @Test fun liveRealWeighedFoodValidation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun inputFile(argument: String): File {
            val name = InstrumentationRegistry.getArguments().getString(argument)
            assumeTrue("Real-food validation requires $argument", name != null)
            return File(context.cacheDir, name!!).canonicalFile.also {
                require(it.parentFile == context.cacheDir.canonicalFile && it.isFile)
            }
        }
        val photoFile = inputFile("ai1PhotoFile")
        val reference = JSONObject(inputFile("ai1ReferenceFile").readText())
        val weight = reference.getDouble("weightGrams")
        require(weight.isFinite() && weight > 0.0)
        require(reference.getString("source").isNotBlank())
        val expected = reference.getJSONObject("portionNutrition")
        val keys = listOf("calories", "protein", "carbs", "fat")
        keys.forEach { key ->
            val value = expected.getDouble(key)
            require(value.isFinite() && value >= 0.0)
        }
        require(expected.getDouble("calories") > 0.0)
        // Remove controlled fixtures so the trial uses real CNF lookups, not seeded food values.
        runBlocking { database.clearAllTables() }
        val image = runBlocking {
            ImageEncoder.toDataUrl(context.contentResolver, Uri.fromFile(photoFile))
        }
        requireNotNull(image) { "Could not decode the supplied real-food photo." }
        compose.runOnIdle { vm.attachImage(image) }
        compose.onNodeWithText("Food weight (g, optional)").performTextInput(weight.toString())
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitUntil(timeoutMillis = 120_000) {
            vm.messages.value.any { it.role == "assistant" && it.text.isNotBlank() } && !vm.isStreaming.value
        }
        val reply = vm.messages.value.last()
        assertFalse("Real-food request failed: ${reply.text}", reply.error)
        val estimate = MacroParser.parse(reply.text)
        val actual = JSONObject().put("calories", estimate.calories).put("protein", estimate.protein)
            .put("carbs", estimate.carb).put("fat", estimate.fat)
        val differences = JSONObject()
        keys.forEach { key ->
            val baseline = expected.getDouble(key)
            val delta = actual.getDouble(key) - baseline
            differences.put(key, JSONObject().put("signedDifference", delta)
                .put("absoluteDifference", abs(delta))
                .put("relativeError", if (baseline > 0.0) abs(delta) / baseline else JSONObject.NULL))
        }
        val report = JSONObject().put("model", settings.model.value).put("weightGrams", weight)
            .put("source", reference.getString("source")).put("reference", expected)
            .put("parsedEstimate", actual).put("differences", differences).put("reply", reply.text)
        // Diagnostic output only: a passing transport/UI test is not an accuracy verdict.
        val chunks = report.toString().chunked(2000)
        chunks.forEachIndexed { index, chunk ->
            Log.i("AI1Validation", "${index + 1}/${chunks.size} $chunk")
        }
        File(context.cacheDir, "ai1-validation-result.json").writeText(report.toString(2))
        assertTrue("The reply did not contain a reviewable macro estimate.", estimate.hasAny)
        assertNull(reply.build)
        runBlocking { assertTrue(database.mealEntryDao().getAllOnce().isEmpty()) }
    }

    private fun verifyMenuAdvice(goal: String) {
        // Synthetic printed menu tests vision/OCR and advisory behavior; it is not a real-food estimate.
        val bitmap = Bitmap.createBitmap(1100, 700, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 38f }
        listOf("TEST MENU - Nutrition listed per dish", "Grilled Chicken Bowl: 420 kcal, 35 g protein",
            "Double Burger: 980 kcal, 45 g protein", "Veggie Soup: 180 kcal, 8 g protein").forEachIndexed { index, line ->
            canvas.drawText(line, 35f, 100f + index * 100f, paint)
        }
        val bytes = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)
        bitmap.recycle()
        val image = "data:image/png;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        compose.runOnIdle { vm.attachImage(image) }
        compose.onNodeWithText("Menu photo").performClick()
        compose.onNodeWithText(goal).performClick()
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitUntil(timeoutMillis = 120_000) {
            vm.messages.value.any { it.role == "assistant" && it.text.isNotBlank() } && !vm.isStreaming.value
        }
        val reply = vm.messages.value.last()
        assertFalse("Menu trial failed: ${reply.text}", reply.error)
        assertFalse(reply.canLogEstimate)
        assertNull(reply.build)
        assertTrue(vm.messages.value.first().text.contains("Menu photo goal: $goal."))
        val answer = reply.text.lowercase()
        assertTrue(answer.contains("chicken") || answer.contains("burger") || answer.contains("soup"))
        assertTrue(answer.contains("420") || answer.contains("980") || answer.contains("180"))
        compose.onNodeWithText("Log this").assertDoesNotExist()
        compose.onNodeWithText("Save as recipe").assertDoesNotExist()
        runBlocking {
            assertEquals(1, database.mealEntryDao().getAllOnce().size)
            assertTrue(database.recipeDao().getAllRecipesOnce().isEmpty())
            assertTrue(database.mealTemplateDao().getAllTemplatesOnce().isEmpty())
        }
    }

    private fun verifyLiveBuild(kind: String) {
        compose.onNodeWithText("Ask about food or macros…").performTextInput(
            "Make a $kind named AI4 Trial from 100 g egg, 100 g chicken breast, and 200 g white rice. " +
                "Use exactly those ingredient names and gram quantities."
        )
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitUntil(timeoutMillis = 120_000) {
            vm.messages.value.any { it.role == "assistant" && it.text.isNotBlank() } && !vm.isStreaming.value
        }
        val reply = vm.messages.value.last()
        assertFalse("Live model returned an error: ${reply.text}", reply.error)
        val preview = requireNotNull(reply.build) { "Expected a recipe/meal preview: ${reply.text}" }
        assertEquals("AI4 Trial", preview.name)
        assertEquals(3, preview.resolved.size)
        assertTrue(preview.skipped.isEmpty())
        assertEquals(568.0, preview.total.kcal, 0.001)
        assertEquals(49.0, preview.total.protein, 0.001)
        assertFalse("Raw JSON must be replaced by the review summary", reply.text.trimStart().startsWith("{"))
        runBlocking {
            assertTrue(database.recipeDao().getAllRecipesOnce().isEmpty())
            assertTrue(database.mealTemplateDao().getAllTemplatesOnce().isEmpty())
        }
        compose.onNodeWithText("Save as $kind").assertIsDisplayed().performClick()
        compose.waitUntil(timeoutMillis = 15_000) { vm.messages.value.last().build == null }
        assertTrue(vm.messages.value.last().text.startsWith("Saved $kind"))
        runBlocking {
            val expected = mapOf("egg" to 1.0, "chicken" to 1.0, "rice" to 2.0)
            if (kind == "recipe") {
                val recipe = database.recipeDao().getAllRecipesOnce().single()
                assertEquals("AI4 Trial", recipe.name)
                assertEquals(expected, database.recipeDao().getIngredients(recipe.id).associate { it.foodId to it.amount })
                assertTrue(database.mealTemplateDao().getAllTemplatesOnce().isEmpty())
            } else {
                val meal = database.mealTemplateDao().getAllTemplatesOnce().single()
                assertEquals("AI4 Trial", meal.name)
                assertEquals(expected, database.mealTemplateDao().getItems(meal.id).associate { it.foodId to it.amount })
                assertTrue(database.recipeDao().getAllRecipesOnce().isEmpty())
            }
        }
    }
}
