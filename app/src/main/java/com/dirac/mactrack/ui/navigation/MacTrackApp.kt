package com.dirac.mactrack.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.ui.theme.StartScreen
import com.dirac.mactrack.ui.theme.ThemeViewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dirac.mactrack.ui.feature.dashboard.DashboardScreen
import com.dirac.mactrack.ui.feature.library.LibraryScreen
import com.dirac.mactrack.ui.feature.goals.GoalsScreen
import com.dirac.mactrack.ui.feature.goals.ReassessGoalsScreen
import com.dirac.mactrack.ui.feature.profile.ProfileScreen
import com.dirac.mactrack.ui.feature.more.MoreScreen
import com.dirac.mactrack.ui.feature.more.FavoriteUnitsScreen
import com.dirac.mactrack.ui.feature.today.TodayScreen
import com.dirac.mactrack.ui.feature.food.CreateFoodScreen
import com.dirac.mactrack.ui.feature.meals.MealsScreen
import com.dirac.mactrack.ui.feature.recipes.RecipesScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.ui.feature.foodsearch.UnifiedSearchScreen
import com.dirac.mactrack.ui.feature.foodsearch.FoodDetailScreen
import com.dirac.mactrack.ui.feature.weight.WeightScreen
import com.dirac.mactrack.ui.feature.trends.TrendsScreen
import com.dirac.mactrack.ui.feature.nutrient.NutrientDetailScreen
import com.dirac.mactrack.ui.feature.ai.AiScreen
import com.dirac.mactrack.ui.feature.ai.AiSettingsScreen
import com.dirac.mactrack.ui.feature.scanner.BarcodeScannerScreen
import com.dirac.mactrack.ui.feature.about.AboutScreen
import com.dirac.mactrack.ui.feature.streak.FoodLogCalendarScreen

@Composable
fun MacTrackApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val app = LocalContext.current.applicationContext as MacTrackApplication

    val tabRoutes = Destination.entries.map { it.route }
    // Hide the floating nav while the keyboard is open (e.g. the AI chat input) so the input docks
    // right onto the keyboard instead of floating a nav-height above it.
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val showBottomBar = currentRoute in tabRoutes && !keyboardOpen

    // Which tab the app opens on (a setting). Read once so it only applies at launch.
    val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
    val startRoute = remember {
        if (themeViewModel.startScreen.value == StartScreen.FOOD_LOG) Destination.FOOD_LOG.route
        else Destination.DASHBOARD.route
    }

    // The AI tab is opt-in (More → Preferences). Hide it from the nav when disabled.
    val aiEnabled by themeViewModel.aiEnabled.collectAsState()
    val navDestinations = if (aiEnabled) Destination.entries.toList()
        else Destination.entries.filter { it != Destination.AI }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp
                ) {
                    navDestinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(destination.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Destination.DASHBOARD.route) {
                DashboardScreen(
                    onOpenProfile = { navController.navigate("profile") },
                    onAddFood = {
                        app.logDateStore.today()
                        navController.navigate("food_search")
                    },
                    onScanFood = {
                        app.logDateStore.today()
                        navController.navigate("scanner")
                    },
                    onOpenTrends = { navController.navigate("trends") },
                    onOpenNutrient = { key -> navController.navigate("nutrient_detail/$key") },
                    onOpenStreak = { navController.navigate("food_calendar") }
                )
            }
            composable("trends") {
                TrendsScreen(onBack = { navController.popBackStack() })
            }
            composable(Destination.FOOD_LOG.route) {
                TodayScreen(
                    onOpenSearch = { navController.navigate("food_search") },
                    onOpenEntry = { entryId -> navController.navigate("food_detail/entry/$entryId") },
                    onOpenNutrient = { key -> navController.navigate("nutrient_detail/$key") },
                    onScanBarcode = { navController.navigate("scanner") }
                )
            }
            composable(
                "nutrient_detail/{nutrient}",
                arguments = listOf(navArgument("nutrient") { type = NavType.StringType })
            ) { backStackEntry ->
                val nutrient = backStackEntry.arguments?.getString("nutrient") ?: "sodium"
                NutrientDetailScreen(nutrientKey = nutrient, onBack = { navController.popBackStack() })
            }
            composable(Destination.AI.route) {
                AiScreen(onOpenSettings = { navController.navigate("ai_settings") })
            }
            composable("ai_settings") {
                AiSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Destination.MORE.route) {
                MoreScreen(
                    onOpenLibrary = { navController.navigate("library") },
                    onOpenGoals = { navController.navigate("goals") },
                    onOpenProfile = { navController.navigate("profile") },
                    onOpenWeight = { navController.navigate("weight") },
                    onOpenAbout = { navController.navigate("about") },
                    onOpenFavoriteUnits = { navController.navigate("favorite_units") },
                )
            }
            composable("weight") {
                WeightScreen(onBack = { navController.popBackStack() })
            }
            composable("about") {
                AboutScreen(onBack = { navController.popBackStack() })
            }
            composable("favorite_units") {
                FavoriteUnitsScreen(onBack = { navController.popBackStack() })
            }
            composable("food_calendar") {
                FoodLogCalendarScreen(onBack = { navController.popBackStack() })
            }
            composable("library") {
                LibraryScreen(
                    onBack = { navController.popBackStack() },
                    onCreateFood = { navController.navigate("create_food") },
                    onCreateMeal = { navController.navigate("create_meal") },
                    onCreateRecipe = { navController.navigate("create_recipe") },
                    onOpenFood = { id -> navController.navigate("edit_food/$id") },
                    onOpenMeal = { id -> navController.navigate("edit_meal/$id") },
                    onOpenRecipe = { id -> navController.navigate("edit_recipe/$id") }
                )
            }
            composable(
                "create_food?barcode={barcode}",
                arguments = listOf(navArgument("barcode") { type = NavType.StringType; defaultValue = "" })
            ) { backStackEntry ->
                val scanned by backStackEntry.savedStateHandle.getStateFlow("scanned_barcode", "").collectAsState()
                CreateFoodScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onScanBarcode = { navController.navigate("scanner_for_result") },
                    scannedBarcode = scanned.ifBlank { null },
                    onScannedConsumed = { backStackEntry.savedStateHandle["scanned_barcode"] = "" }
                )
            }
            composable(
                "edit_food/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { backStackEntry ->
                val scanned by backStackEntry.savedStateHandle.getStateFlow("scanned_barcode", "").collectAsState()
                CreateFoodScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onScanBarcode = { navController.navigate("scanner_for_result") },
                    scannedBarcode = scanned.ifBlank { null },
                    onScannedConsumed = { backStackEntry.savedStateHandle["scanned_barcode"] = "" }
                )
            }
            composable(
                "edit_meal/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) {
                MealsScreen(
                    onBack = { navController.popBackStack() },
                    onAddFoods = { navController.navigate("food_search?picker=meal") },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(
                "edit_recipe/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) {
                RecipesScreen(
                    onBack = { navController.popBackStack() },
                    onAddIngredients = { navController.navigate("food_search?picker=recipe") },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable("create_meal") {
                MealsScreen(
                    onBack = { navController.popBackStack() },
                    onAddFoods = { navController.navigate("food_search?picker=meal") },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable("create_recipe") {
                RecipesScreen(
                    onBack = { navController.popBackStack() },
                    onAddIngredients = { navController.navigate("food_search?picker=recipe") },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable("goals") {
                GoalsScreen(
                    onBack = { navController.popBackStack() },
                    onReassess = { navController.navigate("reassess_goals") }
                )
            }
            composable("reassess_goals") { ReassessGoalsScreen(onBack = { navController.popBackStack() }) }
            composable("profile") {
                ProfileScreen(
                    onBack = { navController.popBackStack() },
                    onReassessGoals = { navController.navigate("reassess_goals") }
                )
            }
            composable(
                "food_search?picker={picker}",
                arguments = listOf(navArgument("picker") { type = NavType.StringType; defaultValue = "" })
            ) { backStackEntry ->
                val picker = backStackEntry.arguments?.getString("picker") ?: ""
                UnifiedSearchScreen(
                    onOpenFood = { source, id -> navController.navigate("food_detail/$source/$id") },
                    onLoggedCart = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                    picker = picker,
                    onDonePicking = { navController.popBackStack() },
                    onCreateFood = { navController.navigate("create_food") },
                    onCreateMeal = { navController.navigate("create_meal") },
                    onCreateRecipe = { navController.navigate("create_recipe") },
                    onScanBarcode = { navController.navigate("scanner") }
                )
            }
            composable("scanner") {
                BarcodeScannerScreen(
                    onBack = { navController.popBackStack() },
                    onResult = { code ->
                        // Reuse the manual barcode path: look the code up in Open Food Facts.
                        navController.navigate("food_detail/branded/$code") {
                            popUpTo("scanner") { inclusive = true }
                        }
                    }
                )
            }
            // Same scanner, but it hands the code back to the screen that opened it (the food editor's
            // barcode field) instead of doing a product lookup.
            composable("scanner_for_result") {
                BarcodeScannerScreen(
                    onBack = { navController.popBackStack() },
                    onResult = { code ->
                        navController.previousBackStackEntry?.savedStateHandle?.set("scanned_barcode", code)
                        navController.popBackStack()
                    }
                )
            }
            composable(
                "food_detail/{source}/{id}",
                arguments = listOf(
                    navArgument("source") { type = NavType.StringType },
                    navArgument("id") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val source = backStackEntry.arguments?.getString("source") ?: ""
                val id = backStackEntry.arguments?.getString("id") ?: ""
                FoodDetailScreen(
                    source = source,
                    id = id,
                    onLogged = {
                        navController.navigate(Destination.FOOD_LOG.route) {
                            popUpTo(navController.graph.startDestinationId)
                            launchSingleTop = true
                        }
                    },
                    onAdded = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                    // Barcode not found in OFF: drop this detail screen and either rescan or create a food.
                    onScanAgain = {
                        navController.navigate("scanner") {
                            popUpTo("food_detail/{source}/{id}") { inclusive = true }
                        }
                    },
                    onCreateFoodWithBarcode = { code ->
                        navController.navigate("create_food?barcode=$code") {
                            popUpTo("food_detail/{source}/{id}") { inclusive = true }
                        }
                    },
                    onEditFood = { foodId -> navController.navigate("edit_food/$foodId") }
                )
            }
        }
    }
}
