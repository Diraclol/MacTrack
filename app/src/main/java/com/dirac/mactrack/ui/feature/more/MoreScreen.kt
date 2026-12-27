package com.dirac.mactrack.ui.feature.more

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.dirac.mactrack.ui.common.FoodRowContent
import com.dirac.mactrack.ui.common.TrackerPanel
import androidx.compose.material3.HorizontalDivider
import com.dirac.mactrack.ui.common.ScreenHeading
import com.dirac.mactrack.ui.common.TrackerChip
import com.dirac.mactrack.ui.theme.FoodLogTotalsMode
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.dirac.mactrack.ui.theme.FoodDensity
import com.dirac.mactrack.ui.theme.FoodLayoutSettings
import com.dirac.mactrack.ui.theme.FoodTextSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.notifications.ReminderScheduler
import com.dirac.mactrack.notifications.WeighInReminderScheduler
import com.dirac.mactrack.ui.common.ProfileAvatar
import com.dirac.mactrack.ui.feature.profile.ProfileViewModel
import com.dirac.mactrack.ui.theme.StartScreen
import com.dirac.mactrack.ui.theme.ThemeMode
import com.dirac.mactrack.ui.theme.ThemeViewModel
import com.dirac.mactrack.ui.theme.WeekStart
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun pretty(name: String) = name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
fun MoreScreen(
    modifier: Modifier = Modifier,
    onOpenLibrary: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenWeight: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenFavoriteUnits: () -> Unit = {},
) {
    val profileViewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory)
    val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
    val statsViewModel: MoreStatsViewModel = viewModel(factory = MoreStatsViewModel.Factory)
    val themeMode by themeViewModel.mode.collectAsState()
    val startScreen by themeViewModel.startScreen.collectAsState()
    val weekStart by themeViewModel.weekStart.collectAsState()
    val avatar by themeViewModel.avatar.collectAsState()
    val avatarPhoto by themeViewModel.avatarPhotoPath.collectAsState()
    val profile by profileViewModel.profile.collectAsState()
    val stats by statsViewModel.stats.collectAsState()
    val context = LocalContext.current
    val versionName = remember {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    }

    val backupViewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory)
    val backupMessage by backupViewModel.message.collectAsState()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { backupViewModel.export(it, context.contentResolver) } }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { backupViewModel.import(it, context.contentResolver) } }
    LaunchedEffect(backupMessage) {
        backupMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            backupViewModel.clearMessage()
        }
    }

    val reminderEnabled by themeViewModel.reminderEnabled.collectAsState()
    val aiEnabled by themeViewModel.aiEnabled.collectAsState()
    val gramsFirst by themeViewModel.gramsFirst.collectAsState()
    val dashboardWeightGraph by themeViewModel.dashboardWeightGraph.collectAsState()
    val foodLayout by themeViewModel.foodLayout.collectAsState()
    val totalsMode by themeViewModel.foodLogTotalsMode.collectAsState()
    val showLogNutrients by themeViewModel.showLogNutrients.collectAsState()
    val showEmptyLogHours by themeViewModel.showEmptyLogHours.collectAsState()
    var showFoodLogSheet by remember { mutableStateOf(false) }
    var showFoodLayoutSheet by remember { mutableStateOf(false) }
    val setReminder = rememberReminderSwitch { on ->
        if (on) ReminderScheduler.schedule(context) else ReminderScheduler.cancel(context)
        themeViewModel.setReminderEnabled(on)
    }
    val weighInEnabled by themeViewModel.weighInReminderEnabled.collectAsState()
    val weighInTime by themeViewModel.weighInReminderTime.collectAsState()
    var showWeighInTime by rememberSaveable { mutableStateOf(false) }
    val setWeighInReminder = rememberReminderSwitch { on ->
        if (on) WeighInReminderScheduler.schedule(context, themeViewModel.weighInReminderTime.value)
        else WeighInReminderScheduler.cancel(context)
        themeViewModel.setWeighInReminderEnabled(on)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        // Extra bottom space so the last row (the version line) scrolls clear of the floating nav pill.
        contentPadding = PaddingValues(top = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeading("More") }
        // Profile header (tap to open the full profile)
        item {
            TrackerPanel(modifier = Modifier.fillMaxWidth().clickable { onOpenProfile() }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(
                            emoji = avatar,
                            photoPath = avatarPhoto,
                            size = 48.dp,
                            emojiStyle = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your profile", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "View and edit your details",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        StatItem("Active streak", "${stats.activeStreak} days")
                        StatItem("Longest streak", "${stats.longestStreak} days")
                        StatItem("Total tracked", "${stats.totalTracked} days")
                    }
                }
            }
        }
        item {
            Text("Tracking", style = MaterialTheme.typography.titleMedium)
        }
        item {
            TrackerPanel(Modifier.fillMaxWidth()) {
                MoreLink("Kitchen", onOpenLibrary)
                MoreDivider()
                MoreLink("Goals", onOpenGoals)
                MoreDivider()
                MoreLink("Weight", onOpenWeight)
                MoreDivider()
                MoreLink("Favorite serving units", onOpenFavoriteUnits)
                MoreDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show grams first", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Start foods at 100 g. Foods you've logged start at your last portion.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = gramsFirst, onCheckedChange = { themeViewModel.setGramsFirst(it) })
                }
            }
        }
        // Preferences
        item {
            Text(
                "PREFERENCES",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        item {
            TrackerPanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Theme", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            TrackerChip(
                                selected = themeMode == mode,
                                onClick = { themeViewModel.setMode(mode) },
                                label = { Text(pretty(mode.name)) }
                            )
                        }
                    }
                    Text("Start screen", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StartScreen.entries.forEach { s ->
                            TrackerChip(
                                selected = startScreen == s,
                                onClick = { themeViewModel.setStartScreen(s) },
                                label = { Text(if (s == StartScreen.DASHBOARD) "Dashboard" else "Food log") }
                            )
                        }
                    }
                    Text("Week starts on", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeekStart.entries.forEach { start ->
                            TrackerChip(
                                selected = weekStart == start,
                                onClick = { themeViewModel.setWeekStart(start) },
                                label = { Text(start.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Log reminder", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "A daily 8 PM nudge to log your food",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = reminderEnabled, onCheckedChange = { setReminder(it) })
                    }
                    SwitchRow(
                        "Weigh-in reminder",
                        "A daily nudge if you haven't logged your weight",
                        weighInEnabled,
                        setWeighInReminder
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(onClickLabel = "Change time") { showWeighInTime = true }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Weigh-in time", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(
                            timeLabel(weighInTime, DateFormat.is24HourFormat(context)),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI assistant", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Adds an AI tab for food/macro help. Needs a free Gemini key and sends what you ask to Google.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = aiEnabled, onCheckedChange = { themeViewModel.setAiEnabled(it) })
                    }
                    Text(
                        "If you've added a Gemini key, you can remove it any time from AI settings (the AI " +
                            "tab). For full safety, also revoke that key in Google AI Studio at " +
                            "aistudio.google.com so it can no longer be used.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        // Display preferences
        item {
            Text(
                "DISPLAY",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        item {
            TrackerPanel(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Weight trend on dashboard", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Show a weight trend graph card on the dashboard",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = dashboardWeightGraph,
                        onCheckedChange = { themeViewModel.setDashboardWeightGraph(it) }
                    )
                }
                MoreDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showFoodLogSheet = true }.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Food Log display", style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOfNotNull(
                                totalsMode.label,
                                "Nutrients".takeIf { showLogNutrients },
                                "Empty hours".takeIf { showEmptyLogHours }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MoreDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showFoodLayoutSheet = true }.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Food layout", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${foodLayout.textSize.name} · ${if (foodLayout.coloredMacros) "Coloured macros" else "Plain macros"} · ${foodLayout.density.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        // Data backup
        item {
            Text(
                "DATA",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        item {
            TrackerPanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Backup", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Export writes a JSON file you can save anywhere; import restores from one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("mactrack-backup.json") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Export") }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Import") }
                    }
                }
            }
        }
        item { TrackerPanel(Modifier.fillMaxWidth()) { MoreLink("About MacTrack", onOpenAbout) } }
        item {
            Text(
                "MacTrack v$versionName",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (showWeighInTime) {
        WeighInTimeDialog(
            initial = weighInTime,
            onDismiss = { showWeighInTime = false },
            onSave = { time ->
                themeViewModel.setWeighInReminderTime(time)
                if (weighInEnabled) WeighInReminderScheduler.schedule(context, time)
                showWeighInTime = false
            }
        )
    }
    if (showFoodLogSheet) {
        FoodLogDisplaySheet(
            totalsMode = totalsMode,
            onTotalsMode = { themeViewModel.setFoodLogTotalsMode(it) },
            showNutrients = showLogNutrients,
            onShowNutrients = { themeViewModel.setShowLogNutrients(it) },
            showEmptyHours = showEmptyLogHours,
            onShowEmptyHours = { themeViewModel.setShowEmptyLogHours(it) },
            onDismiss = { showFoodLogSheet = false }
        )
    }
    if (showFoodLayoutSheet) {
        FoodLayoutSheet(
            settings = foodLayout,
            onChange = { themeViewModel.setFoodLayout(it) },
            onDismiss = { showFoodLayoutSheet = false }
        )
    }
}

// Turning a reminder on first asks for notification permission where Android needs it. If that is
// refused, the reminder stays off.
@Composable
private fun rememberReminderSwitch(onChange: (Boolean) -> Unit): (Boolean) -> Unit {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) onChange(true) }
    return { on ->
        val needsPermission = on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else onChange(on)
    }
}

private fun timeLabel(time: LocalTime, is24Hour: Boolean): String =
    time.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault()))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeighInTimeDialog(initial: LocalTime, onDismiss: () -> Unit, onSave: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute)
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { TimePickerDialogDefaults.Title(displayMode = TimePickerDisplayMode.Picker) },
        confirmButton = {
            TextButton(onClick = { onSave(LocalTime.of(state.hour, state.minute)) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        TimePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodLogDisplaySheet(
    totalsMode: FoodLogTotalsMode,
    onTotalsMode: (FoodLogTotalsMode) -> Unit,
    showNutrients: Boolean,
    onShowNutrients: (Boolean) -> Unit,
    showEmptyHours: Boolean,
    onShowEmptyHours: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Food Log display", style = MaterialTheme.typography.titleLarge)
            Column {
                Text("Calories and macros", style = MaterialTheme.typography.titleMedium)
                Text(
                    "You can also swipe the totals card in the Food Log",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FoodLogTotalsMode.entries.forEach { mode ->
                    TrackerChip(
                        selected = totalsMode == mode,
                        onClick = { onTotalsMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
            SwitchRow("Nutrients", "Show sodium, potassium, fiber and caffeine", showNutrients, onShowNutrients)
            SwitchRow("Empty hours", "Show every hour, so you can add food at any time", showEmptyHours, onShowEmptyHours)
        }
    }
}

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodLayoutSheet(
    settings: FoodLayoutSettings,
    onChange: (FoodLayoutSettings) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Food layout", style = MaterialTheme.typography.titleLarge)
            Text(
                "Live preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                FoodRowContent(
                    foodName = "Greek Yogurt & Berries",
                    quantityLabel = "170 g",
                    proteinG = 18.0,
                    carbG = 14.0,
                    fatG = 4.0,
                    calories = 164.0,
                    layout = settings
                )
            }
            Text("Text size", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FoodTextSize.entries.forEach { size ->
                    TrackerChip(
                        selected = settings.textSize == size,
                        onClick = { onChange(settings.copy(textSize = size)) },
                        label = { Text(size.name) }
                    )
                }
            }
            Text("Density", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FoodDensity.entries.forEach { density ->
                    TrackerChip(
                        selected = settings.density == density,
                        onClick = { onChange(settings.copy(density = density)) },
                        label = { Text(density.name) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Coloured macros", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tint P / C / F values on each food row",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.coloredMacros,
                    onCheckedChange = { onChange(settings.copy(coloredMacros = it)) }
                )
            }
        }
    }
}

@Composable
private fun MoreLink(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MoreDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun RowScope.StatItem(label: String, value: String) {
    Column(modifier = Modifier.weight(1f)) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
