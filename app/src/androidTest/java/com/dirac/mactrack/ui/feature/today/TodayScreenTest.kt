package com.dirac.mactrack.ui.feature.today

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.entity.Recipe
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.repository.ThemeRepository
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.ui.theme.MacTrackTheme
import com.dirac.mactrack.ui.theme.FoodLogTotalsMode
import com.dirac.mactrack.ui.theme.ThemeViewModel
import com.dirac.mactrack.ui.theme.WeekStart
import org.junit.Rule
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters.previousOrSame
import java.util.Locale
import kotlinx.coroutines.runBlocking

@RunWith(AndroidJUnit4::class)
class TodayScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val startDate = LocalDate.now().with(previousOrSame(SUNDAY))
    private lateinit var database: AppDatabase
    private lateinit var themeRepository: ThemeRepository
    private val settingsContext = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        override fun getSharedPreferences(name: String, mode: Int) =
            super.getSharedPreferences("today_screen_test_$name", mode)
    }
    private var scenario: ActivityScenario<ComponentActivity>? = null
    private var requestedHour: Int? = null
    private var editedRecipe: String? = null

    @Before
    fun launchFoodLog() {
        themeRepository = ThemeRepository(settingsContext).apply {
            setFoodLogTotalsMode(FoodLogTotalsMode.Remaining)
            setShowEmptyLogHours(false)
            setShowLogNutrients(false)
            setWeekStart(WeekStart.Sunday)
        }
        val dateStore = LogDateStore().apply { set(startDate) }
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        runBlocking {
            database.goalDao().upsert(Goal(
                calorieGoal = 2100.0, proteinGoalG = 145.0,
                carbGoalG = 225.0, fatGoalG = 68.0,
                createdAt = startDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            ))
            database.mealEntryDao().insert(MealEntry(
                id = "test-yogurt", date = startDate.toString(), timeMinutes = 480,
                foodName = "Greek yogurt", amount = 1.0, calories = 250.0,
                proteinG = 45.0, carbG = 30.0, fatG = 6.0,
                sourceType = "quick", unitLabel = "serving"
            ))
        }
        scenario = ActivityScenario.launch(ComponentActivity::class.java).also { launched ->
            launched.onActivity { activity ->
                activity.setContent {
                    viewModel<ThemeViewModel> { ThemeViewModel(themeRepository) }
                    viewModel<MealLogViewModel> {
                        MealLogViewModel(
                            MealEntryRepository(database.mealEntryDao()),
                            GoalRepository(database.goalDao()),
                            CnfRepository(activity.applicationContext),
                            FoodRepository(database.foodItemDao()),
                            MealTemplateRepository(database.mealTemplateDao()),
                            RecipeRepository(database.recipeDao()),
                            dateStore
                        )
                    }
                    MacTrackTheme {
                        TodayScreen(
                            onOpenSearch = {},
                            onOpenSearchAtHour = { requestedHour = it },
                            onOpenEntry = {},
                            onEditRecipe = { editedRecipe = it }
                        )
                    }
                }
            }

        }
    }

    @After
    fun closeFoodLog() {
        scenario?.close()
        if (::database.isInitialized) database.close()
    }

    @Test
    fun tappingDayInStripUpdatesDateHeader() {
        val targetDate = startDate.plusDays(1)
        val headerFormat = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
        val startHeader = startDate.format(headerFormat).uppercase()
        val targetHeader = targetDate.format(headerFormat).uppercase()

        compose.onNodeWithText(startHeader).assertIsDisplayed()
        compose.onNode(hasClickAction() and hasText(targetDate.dayOfMonth.toString()))
            .assertIsNotSelected()
            .performTouchInput { click() }
        compose.onNode(hasClickAction() and hasText(targetDate.dayOfMonth.toString())).assertIsSelected()
        compose.onNodeWithText(targetHeader).assertIsDisplayed()
        compose.onNodeWithText(startHeader).assertDoesNotExist()
        compose.onNodeWithText("No food logged. Search below to add some.")
            .assertIsDisplayed()
    }

    @Test
    fun mondayWeekStartMovesTheStripButKeepsTheSelectedDay() {
        val format = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
        fun day(date: LocalDate) = compose.onNodeWithContentDescription(date.format(format))
        day(startDate).assertIsSelected()
        day(startDate.plusDays(6)).assertIsDisplayed()

        // The selected Sunday goes from first to last in its week.
        compose.runOnIdle { themeRepository.setWeekStart(WeekStart.Monday) }
        day(startDate.minusDays(6)).assertIsDisplayed()
        day(startDate).assertIsDisplayed().assertIsSelected()
        day(startDate.plusDays(1)).assertIsNotDisplayed()
        compose.onNodeWithText(startDate.format(format).uppercase()).assertIsDisplayed()
    }

    @Test
    fun copiedEntriesPasteOnAnotherDayWithNewIdsAndOriginalTimes() {
        runBlocking {
            val yogurt = requireNotNull(database.mealEntryDao().getById("test-yogurt"))
            database.mealEntryDao().insert(yogurt.copy(id = "test-oats", foodName = "Oats", timeMinutes = 485))
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Oats").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Select entries").performClick()
        compose.onNodeWithText("Greek yogurt").performClick()
        compose.onNodeWithText("Oats").performClick()
        compose.onNodeWithText("2 selected").assertIsDisplayed()
        compose.onNodeWithText("Copy").performClick()

        val nextDay = startDate.plusDays(1)
        compose.onNodeWithContentDescription("Next day").performClick()
        compose.onNodeWithText("Paste").performClick()
        compose.onNode(hasText("Paste") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Oats").fetchSemanticsNodes().isNotEmpty()
        }
        val entries = runBlocking { database.mealEntryDao().getAllOnce() }
        val originals = entries.filter { it.date == startDate.toString() }.sortedBy { it.timeMinutes }
        val copies = entries.filter { it.date == nextDay.toString() }.sortedBy { it.timeMinutes }
        assertEquals(2, originals.size)
        assertEquals(2, copies.size)
        originals.zip(copies).forEach { (original, copy) ->
            org.junit.Assert.assertNotEquals(original.id, copy.id)
            assertEquals(original, copy.copy(
                id = original.id, date = original.date, createdAt = original.createdAt, updatedAt = original.updatedAt
            ))
        }
    }

    @Test
    fun selectedEntryMovesToAnEmptyHourAndRemovalRequiresConfirmation() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Greek yogurt").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Select entries").performClick()
        compose.onNodeWithText("Greek yogurt").performClick()
        compose.onNodeWithText("Move").performClick()
        compose.onNodeWithText("Keep original times").performClick()
        compose.onNodeWithText("1 AM").performClick()
        compose.onNode(hasText("Move") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("1 AM").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(60, runBlocking { database.mealEntryDao().getById("test-yogurt") }?.timeMinutes)

        compose.onNodeWithContentDescription("Select entries").performClick()
        compose.onNodeWithText("Greek yogurt").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Greek yogurt").assertIsDisplayed()
        compose.onNode(hasText("Remove") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Greek yogurt").fetchSemanticsNodes().isEmpty()
        }
        assertNull(runBlocking { database.mealEntryDao().getById("test-yogurt") })
    }

    @Test
    fun nowFillsInTheDestinationButMovesNothingUntilConfirmed() {
        waitForText("Greek yogurt")
        compose.onNodeWithContentDescription("Select entries").performClick()
        compose.onNodeWithText("Greek yogurt").performClick()
        compose.onNodeWithText("Move").performClick()
        val before = LocalDateTime.now()
        compose.onNodeWithText("Now").performClick()
        val after = LocalDateTime.now()
        compose.onNodeWithText("Keep original times").assertDoesNotExist()
        val untouched = requireNotNull(runBlocking { database.mealEntryDao().getById("test-yogurt") })
        assertEquals(startDate.toString() to 480, untouched.date to untouched.timeMinutes)

        compose.onNode(hasText("Move") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            runBlocking { database.mealEntryDao().getById("test-yogurt") } != untouched
        }
        val moved = requireNotNull(runBlocking { database.mealEntryDao().getById("test-yogurt") })
        check(moved.date to moved.timeMinutes in listOf(before, after).map { it.toLocalDate().toString() to it.hour * 60 })
    }

    @Test
    fun editRecipeIsOfferedOnlyWhileTheRecipeExists() {
        val chili = Recipe(id = "chili", name = "Chili")
        runBlocking {
            database.recipeDao().insertRecipe(chili)
            val yogurt = requireNotNull(database.mealEntryDao().getById("test-yogurt"))
            database.mealEntryDao().insert(
                yogurt.copy(id = "test-chili", foodName = "Chili", sourceType = "recipe", sourceId = "chili")
            )
        }
        waitForText("Chili")
        compose.onNodeWithText("Chili").performClick()
        waitForText("Edit recipe")
        compose.onNodeWithText("Editing the recipe changes future logs only. Past entries stay the same.").assertIsDisplayed()
        compose.onNodeWithText("Edit recipe").performClick()
        compose.runOnIdle { assertEquals("chili", editedRecipe) }

        val logged = runBlocking { database.mealEntryDao().getById("test-chili") }
        runBlocking { RecipeRepository(database.recipeDao()).deleteRecipe(chili) }
        compose.onNodeWithText("Chili").performClick()
        waitForText("Done")
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Edit recipe").fetchSemanticsNodes().isEmpty()
        }
        assertEquals(logged, runBlocking { database.mealEntryDao().getById("test-chili") })
    }

    private fun yogurt() = runBlocking { database.mealEntryDao().getById("test-yogurt") }

    private fun waitForYogurt(expected: MealEntry?) =
        compose.waitUntil(timeoutMillis = 10_000) { yogurt() == expected }

    @Test
    fun deletingShowsNoMessageAndClearsAnOlderUndo() {
        addLunchAtNoon()
        invokeYogurtAction("Move to 12 PM")
        waitForText("1 entry moved")
        invokeYogurtAction("Delete Greek yogurt")
        waitForYogurt(null)
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Undo").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("deleted", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Lunch").assertExists()
    }

    // Gives the yogurt another hour to move to without showing all 24, which could scroll it away.
    private fun addLunchAtNoon() {
        val entry = requireNotNull(yogurt())
        runBlocking { database.mealEntryDao().insert(entry.copy(id = "test-lunch", foodName = "Lunch", timeMinutes = 720)) }
        waitForText("12 PM")
    }

    @Test
    fun undoRestoresAMovedEntryAndSitsAboveTheSearchDock() {
        val original = yogurt()
        addLunchAtNoon()
        invokeYogurtAction("Move to 12 PM")
        waitForText("1 entry moved")
        assertEquals(720, yogurt()?.timeMinutes)
        val undo = compose.onNodeWithText("Undo").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val dock = compose.onNodeWithText("Search for a food").fetchSemanticsNode().boundsInRoot
        check(undo.bottom <= dock.top)
        compose.onNodeWithText("Undo").performClick()
        waitForYogurt(original)
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Undo").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun undoOfAMoveKeepsAnEntryEditedSince() {
        addLunchAtNoon()
        invokeYogurtAction("Move to 12 PM")
        waitForText("1 entry moved")
        val edited = requireNotNull(yogurt()).let { it.copy(amount = 2.0, calories = 500.0, updatedAt = it.updatedAt + 1) }
        runBlocking { database.mealEntryDao().insert(edited) }
        compose.onNodeWithText("Undo").performClick()
        waitForText("1 entry changed since, so left as is")
        assertEquals(edited, yogurt())
    }

    @Test
    fun undoOfAPasteRemovesOnlyTheCopies() {
        val original = yogurt()
        waitForText("Greek yogurt")
        compose.onNodeWithContentDescription("Select entries").performClick()
        compose.onNodeWithText("Greek yogurt").performClick()
        compose.onNodeWithText("Copy").performClick()
        compose.onNodeWithText("Paste").performClick()
        compose.onNode(hasText("Paste") and hasAnyAncestor(isDialog())).performClick()
        waitForText("1 entry pasted")
        assertEquals(2, runBlocking { database.mealEntryDao().getAllOnce() }.size)
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            runBlocking { database.mealEntryDao().getAllOnce() } == listOfNotNull(original)
        }
    }

    // The picker labels each day with its full date, e.g. "Monday, December 28, 2026".
    private fun pickerDay(date: LocalDate) = compose.onNode(
        hasText(date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault())), substring = true)
            and hasClickAction() and hasAnyAncestor(isDialog())
    )

    // A day in the same month as the log's day, so the picker shows it without paging.
    private val copyTarget = startDate.plusDays(1).takeIf { it.month == startDate.month } ?: startDate.minusDays(1)

    private fun entriesOn(date: LocalDate) =
        runBlocking { database.mealEntryDao().getAllOnce() }.filter { it.date == date.toString() }

    @Test
    fun copyingTheDayAddsToTheTargetDayAndUndoRemovesOnlyTheCopies() {
        addLunchAtNoon()
        val existing = requireNotNull(yogurt()).copy(id = "test-existing", date = copyTarget.toString(), foodName = "Existing")
        runBlocking { database.mealEntryDao().insert(existing) }
        val originals = entriesOn(startDate)

        compose.onNodeWithContentDescription("Day options").performClick()
        compose.onNodeWithText("Copy day to another date").performClick()
        compose.onNodeWithText("Copy 2 entries to").assertIsDisplayed()
        compose.onNodeWithText("Copy").assertIsNotEnabled()
        pickerDay(startDate).assertIsNotEnabled()
        pickerDay(copyTarget).performClick()
        compose.onNodeWithText("Copy").assertIsEnabled().performClick()

        waitForText("2 entries copied")
        waitForText("Existing")
        val copies = entriesOn(copyTarget) - existing
        assertEquals(listOf(480, 720), copies.map { it.timeMinutes }.sorted())
        assertEquals(originals, entriesOn(startDate))
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { entriesOn(copyTarget) == listOf(existing) }
        assertEquals(originals, entriesOn(startDate))
    }

    @Test
    fun copyingAnHourLeavesOutTheOtherHours() {
        addLunchAtNoon()
        compose.onNodeWithText("8 AM").performClick()
        compose.onNodeWithText("Copy 8 AM to another date").performClick()
        pickerDay(copyTarget).performClick()
        compose.onNodeWithText("Copy").performClick()

        waitForText("1 entry copied")
        assertEquals(listOf("Greek yogurt" to 480), entriesOn(copyTarget).map { it.foodName to it.timeMinutes })
        assertEquals(2, entriesOn(startDate).size)
    }

    @Test
    fun copyIsUnavailableWithNothingToCopy() {
        waitForText("Greek yogurt")
        compose.onNodeWithContentDescription("Day options").assertIsEnabled()
        compose.onNode(hasText("8 AM") and hasClickAction()).assertIsEnabled()

        compose.runOnIdle { themeRepository.setShowEmptyLogHours(true) }
        compose.onNodeWithContentDescription("Next day").performClick()
        waitForText("No food logged. Tap + beside an hour to add food.")
        compose.onNodeWithContentDescription("Day options").assertIsNotEnabled()
        compose.onNodeWithText("12 AM").assertIsDisplayed()
        compose.onNode(hasText("12 AM") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun addButtonsUseTheirHourAndEmptyHoursCanBeShown() {
        val emptyHourAdd = compose.onNodeWithContentDescription("Add food at 12 AM")
        emptyHourAdd.assertDoesNotExist()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("8 AM").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Add food at 8 AM").performClick()
        compose.runOnIdle { assertEquals(8, requestedHour) }

        compose.runOnIdle { themeRepository.setShowEmptyLogHours(true) }
        emptyHourAdd.assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(0, requestedHour) }
        compose.runOnIdle { themeRepository.setShowEmptyLogHours(false) }
        emptyHourAdd.assertDoesNotExist()
    }

    @Test
    fun totalsModesShowRemainingLoggedAndConsumedValues() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("1850 left").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("1850 left").assertIsDisplayed()
        compose.onNodeWithTag("foodLogTotalsPager").performTouchInput { swipeLeft() }
        compose.onNodeWithText("250/2100").assertIsDisplayed()
        assertEquals(FoodLogTotalsMode.Logged, ThemeRepository(settingsContext).foodLogTotalsMode.value)
        compose.onNodeWithText("1850 left").assertDoesNotExist()
        compose.onNodeWithTag("foodLogTotalsPager").performTouchInput { swipeLeft() }
        compose.onNodeWithText("45").assertIsDisplayed()
        compose.onNodeWithText("250/2100").assertDoesNotExist()
        assertEquals(FoodLogTotalsMode.Rings, ThemeRepository(settingsContext).foodLogTotalsMode.value)
    }

    @Test
    fun collapsedHeaderKeepsDateTotalsAndHourControls() {
        val nextDate = startDate.plusDays(1)
        val shortFormat = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
        val fullFormat = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
        waitForText("1850 left")
        val expandedTop = compose.onNodeWithText("8 AM").fetchSemanticsNode().boundsInRoot.top

        compose.onNodeWithContentDescription("Collapse header").performClick()
        compose.onNodeWithTag("foodLogTotalsPager").assertDoesNotExist()
        compose.onNode(hasClickAction() and hasText(nextDate.dayOfMonth.toString())).assertDoesNotExist()
        compose.onNodeWithText(startDate.format(shortFormat)).assertIsDisplayed()
        compose.onNodeWithContentDescription("1850 calories left").assertIsDisplayed()
        compose.onNodeWithContentDescription("100 grams protein left").assertIsDisplayed()
        runBlocking {
            val yogurt = requireNotNull(database.mealEntryDao().getById("test-yogurt"))
            database.mealEntryDao().insert(yogurt.copy(id = "test-feast", foodName = "Feast", calories = 2000.0, proteinG = 0.0))
        }
        waitForText("-150")
        compose.onNodeWithContentDescription("-150 calories left").assertIsDisplayed()
        check(compose.onNodeWithText("8 AM").fetchSemanticsNode().boundsInRoot.top < expandedTop)
        compose.onNodeWithContentDescription("Add food at 8 AM").performClick()
        compose.runOnIdle { assertEquals(8, requestedHour) }

        // The day chosen while collapsed is the one shown after expanding again.
        compose.onNodeWithContentDescription("Next day").performClick()
        compose.onNodeWithText(nextDate.format(shortFormat)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Expand header").performClick()
        compose.onNodeWithText(nextDate.format(fullFormat).uppercase()).assertIsDisplayed()
        compose.onNode(hasClickAction() and hasText(nextDate.dayOfMonth.toString())).assertIsSelected()
    }

    @Test
    fun collapsingKeepsTheSwipedTotalsMode() {
        waitForText("1850 left")
        compose.onNodeWithTag("foodLogTotalsPager").performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("Collapse header").performClick()
        compose.onNodeWithText("Logged").assertIsDisplayed()
        compose.onNodeWithContentDescription("250 of 2100 calories").assertIsDisplayed()
        compose.onNodeWithContentDescription("Expand header").performClick()
        compose.onNodeWithText("250/2100").assertIsDisplayed()
        compose.onNodeWithTag("foodLogTotalsPager").performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("Collapse header").performClick()
        compose.onNodeWithText("Eaten").assertIsDisplayed()
        compose.onNodeWithContentDescription("45 grams protein eaten").assertIsDisplayed()
    }

    @Test
    fun nutrientsFollowTheDisplaySetting() {
        waitForText("1850 left")
        compose.onNodeWithText("Sodium").assertDoesNotExist()
        compose.runOnIdle { themeRepository.setShowLogNutrients(true) }
        compose.onNodeWithText("Sodium").assertIsDisplayed()
    }

    @Test
    fun changingDayShowsItsEarliestHour() {
        val nextDate = startDate.plusDays(1).toString()
        runBlocking {
            val yogurt = requireNotNull(database.mealEntryDao().getById("test-yogurt"))
            database.mealEntryDao().insert(yogurt.copy(id = "next-early", date = nextDate, timeMinutes = 180))
            database.mealEntryDao().insert(yogurt.copy(id = "next-late", date = nextDate))
        }
        waitForText("8 AM")
        compose.onNodeWithContentDescription("Next day").performClick()
        waitForText("3 AM")
        compose.onNodeWithText("3 AM").assertIsDisplayed()
    }

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun swipingRevealsDeleteAndConfirmationRemovesEntry() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Greek yogurt").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Greek yogurt").performTouchInput {
            swipeLeft(durationMillis = 300)
        }
        compose.onNodeWithText("Greek yogurt").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete Greek yogurt")
            .assertIsDisplayed().assertIsEnabled().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Greek yogurt").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("2100 left").assertIsDisplayed()
        assertNull(runBlocking { database.mealEntryDao().getById("test-yogurt") })
    }

    @Test
    fun foodRowActionsMoveAndDeleteWithoutGestures() {
        runBlocking {
            val entry = requireNotNull(database.mealEntryDao().getById("test-yogurt"))
            database.mealEntryDao().insert(entry.copy(id = "test-lunch", foodName = "Lunch", timeMinutes = 720))
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("12 PM").fetchSemanticsNodes().isNotEmpty()
        }
        invokeYogurtAction("Move to 12 PM")
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("8 AM").fetchSemanticsNodes().isEmpty()
        }
        assertEquals(720, runBlocking { database.mealEntryDao().getById("test-yogurt") }?.timeMinutes)
        invokeYogurtAction("Delete Greek yogurt")
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Greek yogurt").fetchSemanticsNodes().isEmpty()
        }
        assertNull(runBlocking { database.mealEntryDao().getById("test-yogurt") })
    }

    private fun invokeYogurtAction(label: String) {
        val actions = compose.onNodeWithText("Greek yogurt").fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        compose.runOnIdle { check(actions.single { it.label == label }.action()) }
    }

    @Test
    fun editingByProteinShowsRoundedServingButSavesFullPrecision() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Greek yogurt").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Greek yogurt").performClick()
        compose.onNode(hasText("Protein") and hasAnyAncestor(isDialog())).performClick()
        compose.onNode(hasText("7") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Calculated serving: 0.16 serving").assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("0.16 serving · 7P 5C 1F").fetchSemanticsNodes().isNotEmpty()
        }
        val saved = requireNotNull(runBlocking { database.mealEntryDao().getById("test-yogurt") })
        assertEquals(7.0 / 45.0, saved.amount, 0.0)
        assertEquals(saved.amount, saved.quantity, 0.0)
        assertEquals(7.0, saved.proteinG, 1e-12)
    }

    @Test
    fun editingTwoDecimalAmountReplacesItOnFirstDigit() {
        runBlocking {
            val entry = requireNotNull(database.mealEntryDao().getById("test-yogurt"))
            database.mealEntryDao().insert(entry.copy(amount = 1.25))
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("1.25 serving", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Greek yogurt").performClick()
        compose.onNode(hasText("2") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Done").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Done").fetchSemanticsNodes().isEmpty()
        }
        val saved = runBlocking { database.mealEntryDao().getById("test-yogurt") }
        assertEquals(2.0, requireNotNull(saved).amount, 0.0)
        assertEquals(400.0, saved.calories, 0.0)
    }

    @Test
    fun selectingHistoricalDayUsesItsGoalInsteadOfTheNewestGoal() {
        val nextDate = startDate.plusDays(1)
        runBlocking {
            database.goalDao().upsert(Goal(
                calorieGoal = 2600.0, proteinGoalG = 160.0,
                carbGoalG = 300.0, fatGoalG = 80.0,
                createdAt = nextDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            ))
        }
        compose.onNode(hasClickAction() and hasText(nextDate.dayOfMonth.toString())).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("2600 left").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasClickAction() and hasText(startDate.dayOfMonth.toString())).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("1850 left").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("1850 left").assertIsDisplayed()
    }
}
