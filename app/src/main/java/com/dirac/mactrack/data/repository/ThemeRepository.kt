package com.dirac.mactrack.data.repository

import android.content.Context
import com.dirac.mactrack.ui.theme.DashboardLayout
import com.dirac.mactrack.ui.theme.DashboardSection
import com.dirac.mactrack.ui.theme.FoodDensity
import com.dirac.mactrack.ui.theme.FoodLayoutSettings
import com.dirac.mactrack.ui.theme.FoodLogTotalsMode
import com.dirac.mactrack.ui.theme.FoodTextSize
import com.dirac.mactrack.ui.theme.StartScreen
import com.dirac.mactrack.ui.theme.ThemeMode
import com.dirac.mactrack.ui.theme.WeekStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime

class ThemeRepository(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(load())
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    private val _startScreen = MutableStateFlow(loadStart())
    val startScreen: StateFlow<StartScreen> = _startScreen.asStateFlow()

    private val _avatar = MutableStateFlow(prefs.getString("avatar_emoji", "🧑") ?: "🧑")
    val avatar: StateFlow<String> = _avatar.asStateFlow()

    // An optional profile photo (a file path written by AvatarStore). When set it takes priority over
    // the emoji avatar; picking an emoji clears it, so the two never both apply.
    private val _avatarPhotoPath = MutableStateFlow(prefs.getString("avatar_photo_path", null))
    val avatarPhotoPath: StateFlow<String?> = _avatarPhotoPath.asStateFlow()

    fun setAvatarPhoto(path: String) {
        prefs.edit().putString("avatar_photo_path", path).apply()
        _avatarPhotoPath.value = path
    }

    fun clearAvatarPhoto() {
        prefs.edit().remove("avatar_photo_path").apply()
        _avatarPhotoPath.value = null
    }

    // The order of the food-log micronutrient cards (user-draggable). Stored as CSV keys.
    private val _nutrientOrder = MutableStateFlow(loadNutrientOrder())
    val nutrientOrder: StateFlow<List<String>> = _nutrientOrder.asStateFlow()

    private val _showEmptyLogHours = MutableStateFlow(prefs.getBoolean("show_empty_log_hours", false))
    val showEmptyLogHours: StateFlow<Boolean> = _showEmptyLogHours.asStateFlow()

    fun setShowEmptyLogHours(show: Boolean) {
        prefs.edit().putBoolean("show_empty_log_hours", show).apply()
        _showEmptyLogHours.value = show
    }

    private val _showLogNutrients = MutableStateFlow(prefs.getBoolean("show_log_nutrients", false))
    val showLogNutrients: StateFlow<Boolean> = _showLogNutrients.asStateFlow()

    fun setShowLogNutrients(show: Boolean) {
        prefs.edit().putBoolean("show_log_nutrients", show).apply()
        _showLogNutrients.value = show
    }

    private val _foodLogTotalsMode = MutableStateFlow(
        FoodLogTotalsMode.entries.firstOrNull { it.name == prefs.getString("food_log_totals_mode", null) }
            ?: FoodLogTotalsMode.Remaining
    )
    val foodLogTotalsMode: StateFlow<FoodLogTotalsMode> = _foodLogTotalsMode.asStateFlow()

    fun setFoodLogTotalsMode(mode: FoodLogTotalsMode) {
        if (_foodLogTotalsMode.value == mode) return
        prefs.edit().putString("food_log_totals_mode", mode.name).apply()
        _foodLogTotalsMode.value = mode
    }

    private val _weekStart = MutableStateFlow(
        WeekStart.entries.firstOrNull { it.name == prefs.getString("week_start", null) } ?: WeekStart.Sunday
    )
    val weekStart: StateFlow<WeekStart> = _weekStart.asStateFlow()

    fun setWeekStart(weekStart: WeekStart) {
        prefs.edit().putString("week_start", weekStart.name).apply()
        _weekStart.value = weekStart
    }

    // Up to 2 serving units the user pins to the FRONT of every food's serving picker. Stored as CSV
    // keys (see FAVORITE_UNIT_CATALOG). Empty by default (no favourites pinned).
    private val _favoriteUnits = MutableStateFlow(loadFavoriteUnits())
    val favoriteUnits: StateFlow<List<String>> = _favoriteUnits.asStateFlow()

    // Start foods at 100 g instead of a serving, unless they were logged before. Off by default.
    private val _gramsFirst = MutableStateFlow(prefs.getBoolean("grams_first", false))
    val gramsFirst: StateFlow<Boolean> = _gramsFirst.asStateFlow()

    fun setGramsFirst(enabled: Boolean) {
        prefs.edit().putBoolean("grams_first", enabled).apply()
        _gramsFirst.value = enabled
    }

    // Daily "log your food" reminder. Off by default.
    private val _reminderEnabled = MutableStateFlow(prefs.getBoolean("reminder_enabled", false))
    val reminderEnabled: StateFlow<Boolean> = _reminderEnabled.asStateFlow()

    fun setReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("reminder_enabled", enabled).apply()
        _reminderEnabled.value = enabled
    }

    // Daily weigh-in reminder, separate from the log reminder. Off by default; the time is stored as
    // minutes after midnight.
    private val _weighInReminderEnabled = MutableStateFlow(prefs.getBoolean("weigh_in_reminder_enabled", false))
    val weighInReminderEnabled: StateFlow<Boolean> = _weighInReminderEnabled.asStateFlow()

    fun setWeighInReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("weigh_in_reminder_enabled", enabled).apply()
        _weighInReminderEnabled.value = enabled
    }

    private val _weighInReminderTime = MutableStateFlow(
        prefs.getInt("weigh_in_reminder_minutes", 8 * 60).let { LocalTime.of(it / 60, it % 60) }
    )
    val weighInReminderTime: StateFlow<LocalTime> = _weighInReminderTime.asStateFlow()

    fun setWeighInReminderTime(time: LocalTime) {
        prefs.edit().putInt("weigh_in_reminder_minutes", time.hour * 60 + time.minute).apply()
        _weighInReminderTime.value = time
    }

    // Whether the AI assistant tab is shown. Off by default: it's opt-in (needs a Gemini key and sends
    // data to the provider), so only users who want it turn it on.
    private val _aiEnabled = MutableStateFlow(prefs.getBoolean("ai_enabled", false))
    val aiEnabled: StateFlow<Boolean> = _aiEnabled.asStateFlow()

    fun setAiEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("ai_enabled", enabled).apply()
        _aiEnabled.value = enabled
    }

    private val _dashboardLayout = MutableStateFlow(loadDashboardLayout())
    internal val dashboardLayout = _dashboardLayout.asStateFlow()

    private val _foodLayout = MutableStateFlow(loadFoodLayout())
    val foodLayout: StateFlow<FoodLayoutSettings> = _foodLayout.asStateFlow()

    fun setFoodLayout(settings: FoodLayoutSettings) {
        prefs.edit()
            .putString("food_text_size", settings.textSize.name)
            .putBoolean("food_colored_macros", settings.coloredMacros)
            .putString("food_density", settings.density.name)
            .apply()
        _foodLayout.value = settings
    }

    private fun loadFoodLayout(): FoodLayoutSettings {
        val textSize = runCatching {
            FoodTextSize.valueOf(prefs.getString("food_text_size", FoodTextSize.Regular.name) ?: FoodTextSize.Regular.name)
        }.getOrDefault(FoodTextSize.Regular)
        val coloredMacros = prefs.getBoolean("food_colored_macros", true)
        val density = runCatching {
            FoodDensity.valueOf(prefs.getString("food_density", FoodDensity.Regular.name) ?: FoodDensity.Regular.name)
        }.getOrDefault(FoodDensity.Regular)
        return FoodLayoutSettings(textSize = textSize, coloredMacros = coloredMacros, density = density)
    }

    fun setDashboardWeightGraph(enabled: Boolean) {
        val layout = _dashboardLayout.value
        val weight = DashboardSection.Weight
        val hidden = if (enabled) layout.hidden - weight else layout.hidden + weight
        setDashboardLayout(layout.copy(hidden = hidden))
    }

    internal fun setDashboardLayout(layout: DashboardLayout) {
        prefs.edit()
            .putString("dashboard_section_order", layout.order.joinToString(",") { it.name })
            .putStringSet("dashboard_hidden_sections", layout.hidden.map { it.name }.toSet())
            .putBoolean("dashboard_weight_graph", DashboardSection.Weight !in layout.hidden)
            .apply()
        _dashboardLayout.value = layout
    }

    private fun loadDashboardLayout(): DashboardLayout {
        val sections = DashboardSection.entries
        val names = sections.associateBy { it.name }
        val savedOrder = prefs.getString("dashboard_section_order", null)
            ?.split(",")?.mapNotNull(names::get)?.distinct().orEmpty()
        val hidden = prefs.getStringSet("dashboard_hidden_sections", null)
            ?.mapNotNull(names::get)?.toSet()
            ?: if (prefs.getBoolean("dashboard_weight_graph", false)) emptySet() else setOf(DashboardSection.Weight)
        return DashboardLayout(savedOrder + sections.filterNot { it in savedOrder }, hidden)
    }

    private fun load(): ThemeMode =
        runCatching {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)

    private fun loadStart(): StartScreen =
        runCatching {
            StartScreen.valueOf(prefs.getString("start_screen", StartScreen.DASHBOARD.name) ?: StartScreen.DASHBOARD.name)
        }.getOrDefault(StartScreen.DASHBOARD)

    fun setMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _mode.value = mode
    }

    fun setStartScreen(startScreen: StartScreen) {
        prefs.edit().putString("start_screen", startScreen.name).apply()
        _startScreen.value = startScreen
    }

    fun setAvatar(emoji: String) {
        // Choosing an emoji also clears any photo, so the emoji becomes the shown avatar.
        prefs.edit().putString("avatar_emoji", emoji).remove("avatar_photo_path").apply()
        _avatar.value = emoji
        _avatarPhotoPath.value = null
    }

    fun setNutrientOrder(order: List<String>) {
        prefs.edit().putString("nutrient_order", order.joinToString(",")).apply()
        _nutrientOrder.value = order
    }

    fun setFavoriteUnits(units: List<String>) {
        val capped = units.take(2)
        prefs.edit().putString("favorite_units", capped.joinToString(",")).apply()
        _favoriteUnits.value = capped
    }

    private fun loadNutrientOrder(): List<String> {
        val known = DEFAULT_NUTRIENT_ORDER
        val saved = prefs.getString("nutrient_order", null)
            ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
        // Keep saved order, drop unknown keys, and append any known key that's missing
        // (so a nutrient added to the app later still appears).
        return if (saved.isNullOrEmpty()) known
        else (saved.filter { it in known } + known.filter { it !in saved }).ifEmpty { known }
    }

    private fun loadFavoriteUnits(): List<String> =
        prefs.getString("favorite_units", null)
            ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.take(2)
            ?: emptyList()

    companion object {
        val DEFAULT_NUTRIENT_ORDER = listOf("sodium", "potassium", "fiber", "caffeine")
    }
}
