package com.dirac.mactrack

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.ui.feature.goals.GoalViewModel
import com.dirac.mactrack.ui.feature.onboarding.OnboardingScreen
import com.dirac.mactrack.ui.navigation.MacTrackApp
import com.dirac.mactrack.ui.theme.MacTrackTheme
import com.dirac.mactrack.ui.theme.ThemeMode
import com.dirac.mactrack.ui.theme.ThemeViewModel
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val app get() = application as MacTrackApplication
    private val dates get() = app.logDateStore

    // A tapped weigh-in reminder that has not reached the Weight screen yet.
    internal var openWeight by mutableStateOf(false)
        private set

    // The app is already open: keep this activity, and its drafts, and only change the screen.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_WEIGHT, false)) openWeight = true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("openWeight", openWeight)
        outState.putLong("selectedDay", dates.current().toEpochDay())
        outState.putBoolean("followsToday", dates.followsToday)
        app.cartRepository.saveTask()?.let { outState.putByteArray("queuedFoods", it) }
        app.ingredientBuilder.saveTask()?.let { outState.putBundle("ingredients", it) }
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Show the branded splash (blue + monogram) until the first Compose frame, then hand off to
        // Theme.MacTrack. Must run before super.onCreate().
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Rotation retains the live carts. Restore only when starting a new activity task
        // or rebuilding one after the app process was reclaimed.
        if (lastNonConfigurationInstance == null) {
            app.cartRepository.startTask(savedInstanceState?.getByteArray("queuedFoods"))
            // The picker can be restored before its parent editor is recreated.
            app.ingredientBuilder.startTask(savedInstanceState?.getBundle("ingredients"))
        }
        if (savedInstanceState?.containsKey("selectedDay") == true) {
            dates.restore(
                LocalDate.ofEpochDay(savedInstanceState.getLong("selectedDay")),
                savedInstanceState.getBoolean("followsToday")
            )
        }
        // The launch intent outlives the tap, so ignore it when rebuilding or reopening from Recents.
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        openWeight = savedInstanceState?.getBoolean("openWeight")
            ?: (!fromRecents && intent.getBooleanExtra(EXTRA_OPEN_WEIGHT, false))
        enableEdgeToEdge()
        setContent {
            val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
            val themeMode by themeViewModel.mode.collectAsState()
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            MacTrackTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val goalViewModel: GoalViewModel = viewModel(factory = GoalViewModel.Factory)
                    val hasGoal by goalViewModel.hasGoal.collectAsState()
                    when (hasGoal) {
                        null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        false -> OnboardingScreen()
                        true -> MacTrackApp(openWeight = openWeight, onWeightOpened = { openWeight = false })
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_OPEN_WEIGHT = "openWeight"

        // The launcher's own action and category, so a later tap on the app icon returns to this task
        // instead of stacking a second MainActivity, which would clear the drafts. The flags reuse an
        // open MainActivity even when a camera or file picker is on top of it.
        internal fun openIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )

        internal fun openWeightIntent(context: Context): Intent =
            openIntent(context).putExtra(EXTRA_OPEN_WEIGHT, true)
    }
}
