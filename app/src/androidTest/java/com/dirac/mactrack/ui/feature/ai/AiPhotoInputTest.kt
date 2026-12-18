package com.dirac.mactrack.ui.feature.ai

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.ai.MenuGoal
import com.dirac.mactrack.data.ai.PhotoMode
import com.dirac.mactrack.data.ai.AiClient
import com.dirac.mactrack.data.ai.AiSettingsStore
import com.dirac.mactrack.data.ai.recipe.IngredientResolver
import com.dirac.mactrack.data.ai.recipe.RecipeMealBuilder
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.*
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.ui.theme.MacTrackTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger

class AiPhotoInputTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var db: AppDatabase
    private lateinit var vm: AiViewModel
    private lateinit var settingsContext: Context
    private var scenario: ActivityScenario<ComponentActivity>? = null
    private lateinit var photo: String
    private val requestPhoto = mutableStateOf(false)
    private val photoPickerLaunches = AtomicInteger()

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        settingsContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                super.getSharedPreferences("photo_input_test_$name", mode)
        }
        val settings = AiSettingsStore(settingsContext)
        // Intentionally malformed URL: submission preparation is tested without any network call/key.
        settings.setBaseUrl("invalid-test-url")
        settings.clearApiKey()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val bytes = ByteArrayOutputStream()
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)
        bitmap.recycle()
        photo = "data:image/png;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        scenario = ActivityScenario.launch(ComponentActivity::class.java).also { launched ->
            launched.onActivity { activity ->
                val registryOwner = object : ActivityResultRegistryOwner {
                    override val activityResultRegistry = object : ActivityResultRegistry() {
                        override fun <I, O> onLaunch(
                            requestCode: Int, contract: ActivityResultContract<I, O>,
                            input: I, options: ActivityOptionsCompat?
                        ) {
                            assertTrue(contract is ActivityResultContracts.PickVisualMedia)
                            photoPickerLaunches.incrementAndGet()
                        }
                    }
                }
                activity.setContent {
                    vm = viewModel<AiViewModel> {
                        val foods = FoodRepository(db.foodItemDao())
                        AiViewModel(AiClient(), settings, MealEntryRepository(db.mealEntryDao()), LogDateStore(),
                            RecipeMealBuilder(IngredientResolver(foods, CnfRepository(context), OpenFoodFactsRepository()),
                                RecipeRepository(db.recipeDao()), MealTemplateRepository(db.mealTemplateDao())))
                    }
                    CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                        MacTrackTheme { AiScreen(onOpenSettings = {}, launchPhotoOnEntry = requestPhoto.value) }
                    }
                }
            }
        }
        compose.runOnIdle { vm.attachImage(photo) }
    }

    @After fun cleanup() {
        scenario?.close()
        db.close()
        settingsContext.getSharedPreferences("ai_settings", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun invalidWeightBlocksUiAndViewModelSubmission() {
        compose.onNodeWithText("Food weight (g, optional)").performTextInput("0")
        compose.onNodeWithContentDescription("Send").assertIsNotEnabled()
        compose.runOnIdle {
            vm.send("Estimate this")
            assertTrue(vm.messages.value.isEmpty())
            assertEquals(photo, vm.pendingImage.value)
        }
    }

    @Test fun shortcutOpensPhotoPickerOnceAndKeepsTheDraft() {
        assertEquals(0, photoPickerLaunches.get())
        compose.runOnIdle { requestPhoto.value = true }
        compose.waitUntil(timeoutMillis = 10_000) { photoPickerLaunches.get() == 1 }
        compose.runOnIdle { vm.setPhotoWeight("175") }
        compose.runOnIdle {
            assertEquals(1, photoPickerLaunches.get())
            assertEquals(photo, vm.pendingImage.value)
            assertTrue(vm.messages.value.isEmpty())
        }
    }

    @Test fun replacingOrRemovingPhotoClearsOldWeight() {
        compose.onNodeWithText("Food weight (g, optional)").performTextInput("200")
        compose.runOnIdle {
            vm.attachImage(photo)
            assertEquals("", vm.photoWeight.value)
        }
        compose.onNodeWithText("Food weight (g, optional)").performTextInput("150")
        compose.onNodeWithContentDescription("Remove photo").performClick()
        compose.onNodeWithText("Food weight (g, optional)").assertDoesNotExist()
        compose.runOnIdle { assertEquals("", vm.photoWeight.value); assertNull(vm.pendingImage.value) }
    }

    @Test fun menuRequiresGoalAndNeverUsesStaleFoodWeight() {
        compose.onNodeWithText("Food weight (g, optional)").performTextInput("200")
        compose.onNodeWithText("Menu photo").performClick()
        compose.onNodeWithText("Food weight (g, optional)").assertDoesNotExist()
        compose.onNodeWithContentDescription("Send").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals("", vm.photoWeight.value)
            vm.send("")
            assertTrue(vm.messages.value.isEmpty())
        }
    }

    @Test fun menuSubmissionCapturesGoalAndDisablesEstimateActions() {
        compose.onNodeWithText("Menu photo").performClick()
        compose.onNodeWithText("Cutting").performClick()
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitUntil(10_000) { vm.messages.value.isNotEmpty() && !vm.isStreaming.value }
        compose.runOnIdle {
            assertTrue(vm.messages.value.first().text.contains("Menu photo goal: Cutting."))
            assertEquals(photo, vm.messages.value.first().imageDataUrl)
            assertFalse(vm.messages.value.last().canLogEstimate)
            assertNull(vm.messages.value.last().build)
            assertNull(vm.menuGoal.value)
            assertEquals(PhotoMode.FOOD, vm.photoMode.value)
        }
        runBlocking { assertTrue(db.mealEntryDao().getAllOnce().isEmpty()) }
    }

    @Test fun replacingPhotoRequiresFreshMenuChoice() {
        compose.onNodeWithText("Menu photo").performClick()
        compose.onNodeWithText("Bulking").performClick()
        compose.runOnIdle {
            vm.attachImage(photo)
            assertEquals(PhotoMode.FOOD, vm.photoMode.value)
            assertNull(vm.menuGoal.value)
        }
        compose.onNodeWithText("Menu photo").performClick()
        compose.onNodeWithContentDescription("Send").assertIsNotEnabled()
    }

    @Test fun sendingPhotoIncludesWeightAndClearsAttachmentWithoutLogging() {
        compose.onNodeWithText("Food weight (g, optional)").performTextInput("150.5")
        compose.onNodeWithContentDescription("Send").performClick()
        compose.waitUntil(10_000) { vm.messages.value.isNotEmpty() && !vm.isStreaming.value }
        compose.runOnIdle {
            val user = vm.messages.value.first()
            assertEquals(photo, user.imageDataUrl)
            assertTrue(user.text.contains("150.5 g"))
            assertTrue(user.text.contains("uncertainty"))
            assertNull(vm.pendingImage.value)
            assertEquals("", vm.photoWeight.value)
        }
        runBlocking { assertTrue(db.mealEntryDao().getAllOnce().isEmpty()) }
    }
}
