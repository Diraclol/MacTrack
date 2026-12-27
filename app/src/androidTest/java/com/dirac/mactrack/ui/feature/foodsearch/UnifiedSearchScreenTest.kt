package com.dirac.mactrack.ui.feature.foodsearch

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.builder.IngredientBuilderRepository
import com.dirac.mactrack.data.cart.CartRepository
import com.dirac.mactrack.data.cart.toCartItem
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.off.HttpReply
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.data.session.SelectedDayPolicy
import com.dirac.mactrack.ui.common.logDestinationLabel
import com.dirac.mactrack.ui.theme.MacTrackTheme
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class UnifiedSearchScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun quickAddKeepsDraftWhileBrowsingOtherTabs() {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, CartRepository(), LogDateStore())
                compose.onNodeWithText("Quick").performScrollTo().performClick()
                compose.onNodeWithText("Name (optional)").performTextInput("Lunch")
                compose.onNodeWithText("Protein (g)").performScrollTo().performTextInput("25")
                compose.onNodeWithText("All").performScrollTo().performClick()
                compose.onNodeWithText("Quick add").assertDoesNotExist()
                compose.onNodeWithText("Quick").performScrollTo().performClick()
                compose.onNodeWithText("Lunch").assertExists()
                compose.onNodeWithText("Macro sum: 100 kcal").assertExists()
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun headerAndQueueReviewUseSelectedDaysGoalsAndLogAtTargetHour() {
        val date = LocalDate.of(2026, 5, 1)
        val dateStore = LogDateStore().apply { set(date) }
        val cart = CartRepository()
        val logged = AtomicBoolean(false)
        val photoRequests = AtomicInteger()
        val existing = MealEntry(
            date = date.toString(), timeMinutes = 8 * 60, foodName = "Greek yogurt", amount = 1.0,
            calories = 250.0, proteinG = 25.0, carbG = 20.0, fatG = 7.0, sourceType = "quick"
        )
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            runBlocking {
                val created = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                database.goalDao().upsert(Goal(calorieGoal = 2100.0, proteinGoalG = 140.0,
                    carbGoalG = 220.0, fatGoalG = 70.0, createdAt = created))
                database.goalDao().upsert(Goal(calorieGoal = 2500.0, proteinGoalG = 140.0,
                    carbGoalG = 220.0, fatGoalG = 70.0, createdAt = created + 172_800_000L))
                database.mealEntryDao().insert(existing)
            }
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, cart, dateStore, onLogged = { logged.set(true) },
                    onOpenAiPhoto = { photoRequests.incrementAndGet() })
                compose.waitUntil(timeoutMillis = 10_000) {
                    compose.onAllNodesWithText("1850 kcal left").fetchSemanticsNodes().isNotEmpty()
                }
                val destination = logDestinationLabel(date, 12, dateStore.today.value)
                compose.onNodeWithText(destination).assertIsDisplayed()
                compose.onNodeWithContentDescription("Log 0 staged entries").assertIsNotEnabled()
                val item = existing.toCartItem()
                compose.runOnIdle { cart.forDay(date).add(item) }
                compose.onNodeWithText("1 staged").assertIsDisplayed()
                compose.onNodeWithContentDescription("Choose food photo for AI").assertIsDisplayed().performClick()
                assertEquals(1, photoRequests.get())
                assertEquals(item.id, cart.forDay(date).items.value.single().id)
                compose.onNodeWithText("1850 kcal left").assertIsDisplayed()
                val second = existing.copy(foodName = "Pasta", calories = 1700.0, proteinG = 5.0,
                    carbG = 220.0, fatG = 2.0).toCartItem()
                compose.runOnIdle { cart.forDay(date).add(second) }
                compose.onNodeWithText("2 queued · Review").performClick()
                compose.onNode(hasText(destination) and hasAnyAncestor(isDialog())).assertIsDisplayed()
                compose.onNodeWithText("1600 kcal left").assertIsDisplayed()
                compose.onNodeWithText("90 g left").assertIsDisplayed()
                compose.onAllNodesWithText("100 kcal over").assertCountEquals(2)
                compose.onAllNodesWithText("40 g over").assertCountEquals(2)
                compose.onNodeWithContentDescription("Remove Pasta").performClick()
                compose.onAllNodesWithText("100 kcal over").assertCountEquals(0)
                compose.onAllNodesWithText("1600 kcal left").assertCountEquals(2)
                compose.onNodeWithText("Edit").performClick()
                compose.onNode(hasText("Fat") and hasAnyAncestor(isDialog()) and hasClickAction())
                    .performClick()
                compose.onNode(hasText("1") and hasAnyAncestor(isDialog())).performClick()
                compose.onNodeWithText("Calculated serving: 0.14 serving").assertIsDisplayed()
                scenario.recreate()
                launchSearch(scenario, database, cart, dateStore, onLogged = { logged.set(true) })
                compose.onNodeWithText("Calculated serving: 0.14 serving").assertIsDisplayed()
                compose.onNodeWithText("Save").performClick()
                compose.onNodeWithText("Back to search").performClick()
                compose.onNodeWithContentDescription("Log 1 staged entry").performClick()
                compose.waitUntil(timeoutMillis = 10_000) { logged.get() }
                val saved = checkNotNull(runBlocking { database.mealEntryDao().getById(item.id) })
                assertEquals(date.toString(), saved.date)
                assertEquals(12 * 60, saved.timeMinutes)
                assertEquals(1.0 / 7.0, saved.amount, 0.0)
                assertEquals(saved.amount, saved.quantity, 0.0)
                assertEquals(250.0 / 7.0, saved.calories, 1e-12)
                assertEquals(emptyList<Any>(), cart.forDay(date).items.value)
            }
        } finally {
            database.close()
        }
    }
    @Test
    fun goToFoodsRankForTheSelectedHourAndStageTheLatestPortion() {
        val date = LocalDate.of(2026, 5, 1)
        val dateStore = LogDateStore().apply { set(date) }
        val cart = CartRepository()
        val oats = MealEntry(
            id = "oats-latest", date = date.minusDays(2).toString(), timeMinutes = 12 * 60 + 10,
            foodName = "Oats", amount = 1.5, calories = 250.0, proteinG = 8.0, carbG = 42.0,
            fatG = 5.0, sourceType = "cnf", sourceId = "oats", unitLabel = "bowl"
        )
        val yogurt = oats.copy(id = "yogurt", date = date.minusDays(1).toString(), foodName = "Yogurt",
            amount = 1.0, sourceType = "custom", sourceId = "yogurt", unitLabel = "cup")
        val tofu = yogurt.copy(id = "tofu", date = date.minusDays(3).toString(), foodName = "Tofu", sourceId = "tofu")
        val wrongHour = yogurt.copy(id = "snack", date = date.toString(), timeMinutes = 15 * 60,
            foodName = "Afternoon snack", sourceId = "snack")
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            runBlocking {
                database.mealEntryDao().insertAll(listOf(
                    oats.copy(id = "oats-previous", date = date.minusDays(5).toString(), amount = 1.0),
                    oats, yogurt, tofu, wrongHour,
                    yogurt.copy(id = "old", date = date.minusDays(45).toString(), sourceId = "old"),
                    yogurt.copy(id = "future", date = date.plusDays(1).toString(), sourceId = "future")
                ))
                val ranked = MealEntryRepository(database.mealEntryDao()).getGoToFoods(date, 12).first()
                assertEquals(listOf(oats.id, yogurt.id, tofu.id), ranked.map { it.id })
            }
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, cart, dateStore)
                compose.onNodeWithContentDescription("Choose food photo for AI").assertDoesNotExist()
                compose.waitUntil(timeoutMillis = 10_000) {
                    compose.onAllNodesWithText("Go-to foods").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText("Go-to foods").assertIsDisplayed()
                compose.onNodeWithContentDescription("Add Oats to cart").performClick()
                assertEquals(1.5, cart.forDay(date).items.value.single().amount, 0.0)
                compose.onNode(hasSetTextAction()).performTextInput("zz")
                compose.onNodeWithText("Go-to foods").assertDoesNotExist()
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun missingHourSaysCurrentTimeAndIngredientPickerHasNoDestination() {
        val dateStore = LogDateStore().apply { set(LocalDate.of(2026, 5, 1)) }
        val expected = logDestinationLabel(dateStore.current(), null, dateStore.today.value)
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, CartRepository(), dateStore, targetHour = null)
                compose.onNodeWithText(expected).assertIsDisplayed()
                launchSearch(scenario, database, CartRepository(), dateStore, targetHour = null, picker = "recipe")
                compose.onNodeWithText("Add ingredient").assertIsDisplayed()
                compose.onNodeWithText(expected).assertDoesNotExist()
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun quickAddReadsCommasAndRefusesNegativeNumbers() {
        val dateStore = LogDateStore()
        val logged = AtomicBoolean(false)
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, CartRepository(), dateStore, onLogged = { logged.set(true) })
                compose.onNodeWithText("Quick").performScrollTo().performClick()
                val calories = compose.onNodeWithText("Calories (blank = use macro sum)")
                calories.performScrollTo().performTextReplacement("-300")
                compose.onNodeWithText("Add to food log").performScrollTo().assertIsNotEnabled()
                calories.performScrollTo().performTextReplacement("1,250")
                compose.onNodeWithText("Protein (g)").performScrollTo().performTextReplacement("12,5")
                compose.onNodeWithText("Add to food log").performScrollTo().performClick()
                compose.waitUntil(timeoutMillis = 10_000) { logged.get() }
                val saved = runBlocking {
                    database.mealEntryDao().getForDate(dateStore.current().toString()).first().single()
                }
                assertEquals(1250.0, saved.calories, 0.0)
                assertEquals(12.5, saved.proteinG, 0.0)
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun drinkCalculatorSurvivesRotationAndLogsOnceToTheSelectedDayAndHour() {
        val date = LocalDate.of(2026, 5, 1)
        val dateStore = LogDateStore().apply { set(date) }
        val loggedCount = AtomicInteger()
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, CartRepository(), dateStore, onLogged = { loggedCount.incrementAndGet() })
                compose.onNodeWithText("Quick").performScrollTo().performClick()
                compose.onNodeWithText("Alcoholic drink calculator").performScrollTo().performClick()
                compose.onNodeWithText("Add to food log").performScrollTo().assertIsNotEnabled()
                compose.onNodeWithText("Beer").performScrollTo().performClick()
                compose.onNodeWithText("Total: 98 kcal").assertExists()
                compose.onNodeWithText("Strength (% ABV)").performScrollTo().performTextReplacement("101")
                compose.onNodeWithText("Enter a strength above 0 and up to 100").assertExists()
                compose.onNodeWithText("Add to food log").performScrollTo().assertIsNotEnabled()
                compose.onNodeWithText("Strength (% ABV)").performScrollTo().performTextReplacement("5,0")
                compose.onNodeWithText("Carbs (g, optional)").performScrollTo().performTextReplacement("12,5")
                scenario.recreate()
                launchSearch(scenario, database, CartRepository(), dateStore, onLogged = { loggedCount.incrementAndGet() })
                compose.onNodeWithText("Total: 148 kcal").assertExists()
                compose.onNodeWithText("Add to food log").performScrollTo().performTouchInput { doubleClick() }
                compose.waitUntil(timeoutMillis = 10_000) { loggedCount.get() > 0 }
                compose.waitForIdle()
                val saved = runBlocking { database.mealEntryDao().getForDate(date.toString()).first().single() }
                assertEquals(1, loggedCount.get())
                assertEquals("Drink", saved.foodName)
                assertEquals(12 * 60, saved.timeMinutes)
                assertEquals(148.03, saved.calories, 0.01)
                assertEquals(12.5, saved.carbG, 0.0)
                assertEquals(0.0, saved.proteinG, 0.0)
                assertEquals(0.0, saved.fatG, 0.0)
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun stagedFoodCannotBeLoggedSilentlyOnAnotherDay() {
        val firstDay = LocalDate.of(2026, 5, 1)
        var today = firstDay
        val dateStore = LogDateStore { today }
        val logged = AtomicBoolean(false)
        val cart = CartRepository()
        val food = MealEntry(
            date = firstDay.minusDays(2).toString(), timeMinutes = 720, foodName = "Oats",
            amount = 1.0, calories = 250.0, proteinG = 8.0, carbG = 42.0, fatG = 5.0,
            sourceType = "custom", sourceId = "oats", unitLabel = "bowl"
        )
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, cart, dateStore, onLogged = { logged.set(true) }, targetHour = null)
                compose.waitForIdle()
                lateinit var vm: UnifiedSearchViewModel
                scenario.onActivity { activity ->
                    vm = ViewModelProvider(activity)[UnifiedSearchViewModel::class.java]
                    vm.addRecentToCart(food)
                }
                compose.onNodeWithText("1 staged").assertIsDisplayed()
                compose.runOnIdle {
                    today = firstDay.plusDays(1)
                    dateStore.refreshToday(SelectedDayPolicy.FOLLOW)
                    vm.logCart(today, null, {}, { error("Log failed") })
                }
                compose.onNodeWithContentDescription("Log 0 staged entries").assertIsNotEnabled()
                runBlocking { assertEquals(emptyList<MealEntry>(), database.mealEntryDao().getAllOnce()) }

                compose.runOnIdle { vm.addRecentToCart(food.copy(foodName = "Toast")) }
                compose.onNodeWithContentDescription("Log 1 staged entry").performClick()
                compose.waitUntil(10_000) { logged.get() }
                val saved = runBlocking { database.mealEntryDao().getAllOnce().single() }
                assertEquals("Toast", saved.foodName)
                assertEquals(today.toString(), saved.date)

                compose.runOnIdle { dateStore.set(firstDay) }
                compose.onNodeWithText("1 staged").assertIsDisplayed()
                assertEquals("Oats", cart.forDay(firstDay).items.value.single().name)
                compose.runOnIdle {
                    dateStore.set(today)
                    vm.addRecentToCart(food.copy(foodName = "Coffee"))
                    vm.discardCart(today)
                }
                assertEquals(emptyList<Any>(), cart.forDay(today).items.value)
                assertEquals("Oats", cart.forDay(firstDay).items.value.single().name)
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun pendingLookupStaysOnOriginalDayWhenOtherDayIsDiscarded() {
        val day = LocalDate.of(2026, 5, 1)
        val dateStore = LogDateStore { day }
        val cart = CartRepository()
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            val food = FoodItem(name = "Rice", calories = 160.0, proteinG = 3.0, carbG = 35.0, fatG = 1.0)
            runBlocking { database.foodItemDao().upsert(food) }
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, cart, dateStore)
                compose.waitForIdle()
                scenario.onActivity { activity ->
                    val vm = ViewModelProvider(activity)[UnifiedSearchViewModel::class.java]
                    // The lookup returns to the main thread only after this block finishes.
                    vm.addToCart("custom", food.id)
                    dateStore.set(day.plusDays(1))
                    vm.discardCart(dateStore.current())
                }
                compose.waitUntil(10_000) { cart.forDay(day).items.value.isNotEmpty() }
                assertEquals("Rice", cart.forDay(day).items.value.single().name)
                compose.onNodeWithContentDescription("Log 0 staged entries").assertIsNotEnabled()
                compose.runOnIdle { dateStore.set(day) }
                compose.onNodeWithText("1 staged").assertIsDisplayed()
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun incompleteItemsOfferRepairAndNeverQueueAPartialMeal() {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            val meals = MealTemplateRepository(database.mealTemplateDao())
            val items = listOf("a" to 1.0, "missing" to 2.0)
            val id = runBlocking {
                FoodRepository(database.foodItemDao()).addFood(
                    FoodItem(id = "a", name = "Apple", calories = 80.0, proteinG = 0.0, carbG = 20.0, fatG = 0.0)
                )
                meals.saveTemplate("Lunch", items)
                RecipeRepository(database.recipeDao()).saveRecipe("Pie", 1.0, null, null, items)
                meals.getTemplates().first().single().id
            }
            val cart = CartRepository()
            val dates = LogDateStore()
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, cart, dates)
                compose.onNodeWithText("Meals").performScrollTo().performClick()
                compose.waitUntil(10_000) { compose.onAllNodesWithText("Repair").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithContentDescription("Add Lunch to cart").assertDoesNotExist()
                lateinit var vm: UnifiedSearchViewModel
                scenario.onActivity { activity ->
                    vm = ViewModelProvider(activity)[UnifiedSearchViewModel::class.java]
                    vm.addTemplateToCart(id)
                }
                compose.waitUntil(10_000) { !vm.hasQueuedFoods(dates.current()) }
                assertEquals(0, cart.forDay(dates.current()).items.value.size)
                compose.onNodeWithText("Recipes").performScrollTo().performClick()
                compose.waitUntil(10_000) { compose.onAllNodesWithText("Repair").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithContentDescription("Log Pie").assertDoesNotExist()
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun gramsFirstRowsShowAndAddOneHundredGramsOrTheLastPortion() = checkFoodRows(
        gramsFirst = true,
        oats = "380 cal · 13P 67C 7F · per 100 g", oatsPortion = 100.0 to "g",
        rice = "Last 2 serving · 260 cal · 5P 56C 1F", ricePortion = 2.0 to "serving"
    )

    @Test
    fun rowsKeepTheirServingWhenGramsFirstIsOff() = checkFoodRows(
        gramsFirst = false,
        oats = "152 cal · 5P 27C 3F · per 40 g", oatsPortion = 1.0 to "serving",
        rice = "130 cal · 3P 28C 0F · per 100 g", ricePortion = 1.0 to "serving"
    )

    // Both foods weigh a known amount; only rice has been logged before.
    private fun checkFoodRows(
        gramsFirst: Boolean, oats: String, oatsPortion: Pair<Double, String>, rice: String, ricePortion: Pair<Double, String>
    ) {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            runBlocking {
                database.foodItemDao().upsert(FoodItem(id = "oats", name = "Oats", calories = 152.0, proteinG = 5.2,
                    carbG = 26.8, fatG = 2.8, servingSize = 40.0, servingUnit = "g"))
                database.foodItemDao().upsert(FoodItem(id = "rice", name = "Rice", calories = 130.0, proteinG = 2.7,
                    carbG = 28.0, fatG = 0.3, servingSize = 100.0, servingUnit = "g"))
                database.mealEntryDao().insert(MealEntry(date = "2026-05-01", timeMinutes = 720, foodName = "Rice",
                    amount = 2.0, quantity = 200.0, unit = "g", calories = 260.0, proteinG = 5.4, carbG = 56.0,
                    fatG = 0.6, sourceType = "custom", sourceId = "rice", unitLabel = "serving"))
            }
            val cart = CartRepository()
            val dates = LogDateStore()
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, cart, dates, gramsFirst = gramsFirst)
                compose.onNodeWithText("Foods").performScrollTo().performClick()
                for (line in listOf(oats, rice)) compose.waitUntil(10_000) {
                    compose.onAllNodesWithText(line).fetchSemanticsNodes().isNotEmpty()
                }
                val items = cart.forDay(dates.current()).items
                compose.onNodeWithContentDescription("Add Oats to cart").performClick()
                compose.waitUntil(10_000) { items.value.size == 1 }
                compose.onNodeWithContentDescription("Add Rice to cart").performClick()
                compose.waitUntil(10_000) { items.value.size == 2 }
                assertEquals(listOf(oatsPortion, ricePortion), items.value.map { it.amount to it.unitLabel })
            }
        } finally {
            database.close()
        }
    }

    private val brandedHits = """{"products":[{"code":"123","product_name":"Test bar",
        "nutriments":{"energy-kcal_100g":400,"proteins_100g":10,"carbohydrates_100g":60,"fat_100g":12}}]}"""

    @Test
    fun failedBrandedAddExplainsAndRetries() {
        val date = LocalDate.of(2026, 5, 1)
        val cart = CartRepository()
        val online = AtomicBoolean(false)
        val openFoodFacts = OpenFoodFactsRepository { url, _ ->
            when {
                "search.pl" in url -> HttpReply(200, brandedHits)
                online.get() -> HttpReply(200, """{"status":1,"product":{"product_name":"Test bar",
                    "nutriments":{"energy-kcal_100g":400}}}""")
                else -> throw IOException("offline")
            }
        }
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchSearch(scenario, database, cart, LogDateStore().apply { set(date) }, openFoodFacts = openFoodFacts)
                compose.onNode(hasSetTextAction()).performTextInput("zzbar")
                waitForText("Test bar")
                compose.onNodeWithContentDescription("Add Test bar", substring = true).performClick()
                waitForText("Couldn’t reach Open Food Facts")
                assertEquals(emptyList<Any>(), cart.forDay(date).items.value)

                online.set(true)
                compose.onNodeWithText("Try again").performClick()
                compose.onNodeWithText("Couldn’t reach Open Food Facts").assertDoesNotExist()
                compose.waitUntil(timeoutMillis = 15_000) { cart.forDay(date).items.value.isNotEmpty() }
                assertEquals("123", cart.forDay(date).items.value.single().sourceId)
            }
        } finally {
            database.close()
        }
    }

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 15_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun launchSearch(
        scenario: ActivityScenario<ComponentActivity>,
        database: AppDatabase,
        cart: CartRepository,
        dateStore: LogDateStore,
        onLogged: () -> Unit = {},
        onOpenAiPhoto: (() -> Unit)? = null,
        targetHour: Int? = 12,
        picker: String = "",
        gramsFirst: Boolean = false,
        openFoodFacts: OpenFoodFactsRepository = OpenFoodFactsRepository()
    ) {
        scenario.onActivity { activity ->
            activity.setContent {
                viewModel<UnifiedSearchViewModel> {
                    UnifiedSearchViewModel(
                        FoodRepository(database.foodItemDao()), CnfRepository(activity.applicationContext),
                        cart, MealEntryRepository(database.mealEntryDao()),
                        MealTemplateRepository(database.mealTemplateDao()), RecipeRepository(database.recipeDao()),
                        IngredientBuilderRepository(), dateStore, openFoodFacts,
                        GoalRepository(database.goalDao()), gramsFirst = MutableStateFlow(gramsFirst)
                    )
                }
                MacTrackTheme {
                    UnifiedSearchScreen(
                        onOpenFood = { _, _ -> }, onLoggedCart = onLogged, onBack = {}, targetHour = targetHour,
                        onOpenAiPhoto = onOpenAiPhoto, picker = picker
                    )
                }
            }
        }
    }
}
