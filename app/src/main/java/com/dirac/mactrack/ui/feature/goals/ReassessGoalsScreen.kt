package com.dirac.mactrack.ui.feature.goals

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.dirac.mactrack.ui.common.parseNumber
import com.dirac.mactrack.ui.common.numberError
import com.dirac.mactrack.ui.common.isBadNumber
import com.dirac.mactrack.ui.common.TrackerPanel
import com.dirac.mactrack.ui.common.TrackerChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.dirac.mactrack.data.entity.isValidWeightKg
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.domain.calc.ActivityLevel
import com.dirac.mactrack.domain.calc.FatLevel
import com.dirac.mactrack.domain.calc.GoalType
import com.dirac.mactrack.domain.calc.MacroTargets
import com.dirac.mactrack.domain.calc.ProteinLevel
import com.dirac.mactrack.domain.calc.Sex
import com.dirac.mactrack.domain.calc.basalMetabolicRate
import com.dirac.mactrack.domain.calc.macroTargets
import com.dirac.mactrack.domain.calc.tdee
import com.dirac.mactrack.ui.common.BackBar
import com.dirac.mactrack.ui.common.oneDecimal
import com.dirac.mactrack.ui.feature.profile.ProfileViewModel
import kotlin.math.roundToInt

private fun pretty(name: String) = name.lowercase().replaceFirstChar { it.uppercase() }
// Drop a trailing ".0" so "16.0" reads as "16" but "16.5" stays "16.5".
private fun trimPct(x: Double): String = if (x % 1.0 == 0.0) x.toInt().toString() else x.toString()
private inline fun <reified T : Enum<T>> parseEnum(value: String, default: T): T =
    runCatching { enumValueOf<T>(value) }.getOrDefault(default)

// Reassess goals: a popup offers "Recalculate" (the TDEE algorithm, adjusting activity / goal /
// protein / fat; weight comes from the latest weigh-in) or "Custom (advanced)" (set the targets by hand).
@Composable
fun ReassessGoalsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val goalViewModel: GoalViewModel = viewModel(factory = GoalViewModel.Factory)
    val profileViewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory)
    val profile by profileViewModel.profile.collectAsState()
    val currentGoal by goalViewModel.latestGoal.collectAsState()

    // null = show the chooser popup; "algo" or "custom" once chosen.
    var mode by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BackBar("Reassess goals", onBack)

        when (mode) {
            "algo" -> AlgoReassess(
                profile = profile,
                onSwitch = { mode = null },
                onSave = { levels, targets ->
                    val p = profile ?: return@AlgoReassess
                    profileViewModel.saveProfile(
                        sex = p.sex, age = p.age, weightKg = p.weightKg, heightCm = p.heightCm,
                        activityLevel = levels.activity.name, goalType = levels.goal.name,
                        proteinLevel = levels.protein.name, fatLevel = levels.fat.name
                    )
                    goalViewModel.saveGoal(targets.calories, targets.proteinG, targets.carbG, targets.fatG)
                    onBack()
                }
            )
            "custom" -> CustomReassess(
                calorie = currentGoal?.calorieGoal,
                proteinG = currentGoal?.proteinGoalG,
                carbG = currentGoal?.carbGoalG,
                fatG = currentGoal?.fatGoalG,
                onSwitch = { mode = null },
                onSave = { c, p, ca, f -> goalViewModel.saveGoal(c, p, ca, f); onBack() }
            )
            else -> Text(
                "Choose how to reassess your goals.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (mode == null) {
        AlertDialog(
            onDismissRequest = onBack,
            title = { Text("Reassess your goals") },
            text = { Text("Recalculate from your profile with the app's TDEE algorithm, or set custom targets yourself.") },
            confirmButton = { TextButton(onClick = { mode = "algo" }) { Text("Recalculate (TDEE)") } },
            dismissButton = { TextButton(onClick = { mode = "custom" }) { Text("Custom (advanced)") } }
        )
    }
}

private data class Levels(
    val activity: ActivityLevel,
    val goal: GoalType,
    val protein: ProteinLevel,
    val fat: FatLevel
)

@Composable
private fun AlgoReassess(
    profile: com.dirac.mactrack.data.entity.UserProfile?,
    onSwitch: () -> Unit,
    onSave: (Levels, MacroTargets) -> Unit
) {
    val p = profile
    if (p == null) {
        Text("Complete onboarding first so we have your height, weight, and age.")
        TextButton(onClick = onSwitch) { Text("Use custom instead") }
        return
    }

    if (!isValidWeightKg(p.weightKg)) {
        Text("Log a weight between 20 and 500 kg before recalculating your goals.")
        TextButton(onClick = onSwitch) { Text("Use custom instead") }
        return
    }

    var activity by rememberSaveable(p) { mutableStateOf(parseEnum(p.activityLevel, ActivityLevel.SEDENTARY)) }
    var goal by rememberSaveable(p) { mutableStateOf(parseEnum(p.goalType, GoalType.MAINTAIN)) }
    var protein by rememberSaveable(p) { mutableStateOf(parseEnum(p.proteinLevel, ProteinLevel.MODERATE)) }
    var fat by rememberSaveable(p) { mutableStateOf(parseEnum(p.fatLevel, FatLevel.MODERATE)) }
    var showAdvancedGoals by rememberSaveable { mutableStateOf(goal.advanced) }

    // Katch-McArdle when body fat is on file (most accurate), else Mifflin-St Jeor.
    val usingKatch = p.bodyFatPct != null && p.bodyFatPct > 0.0
    val bmr = basalMetabolicRate(parseEnum(p.sex, Sex.MALE), p.weightKg, p.heightCm, p.age, p.bodyFatPct)
    val maintenance = tdee(bmr, activity)
    val target = maintenance + goal.defaultAdjustment
    val targets = macroTargets(target, p.weightKg * 2.20462, protein.gramsPerLb, fat.fraction)

    Text("Recalculate (TDEE)", style = MaterialTheme.typography.titleMedium)
    Text("Uses your current weight, ${oneDecimal(p.weightKg)} kg. Adjust the four levers below.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    ChipGroup("Activity level", ActivityLevel.entries, activity, { pretty(it.name) }) { activity = it }
    ChipGroup("Goal", GoalType.entries.filter { !it.advanced || showAdvancedGoals }, goal, { it.label }) { goal = it }
    TextButton(onClick = { showAdvancedGoals = !showAdvancedGoals }) {
        Text(if (showAdvancedGoals) "Fewer goal options" else "Advanced goals")
    }
    ChipGroup("Protein", ProteinLevel.entries, protein, { pretty(it.name) }) { protein = it }
    ChipGroup("Fat", FatLevel.entries, fat, { pretty(it.name) }) { fat = it }

    TrackerPanel(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Maintenance (TDEE): ${maintenance.roundToInt()} cal", style = MaterialTheme.typography.bodyMedium)
            Text("Target: ${targets.calories.roundToInt()} cal", style = MaterialTheme.typography.titleSmall)
            Text("Protein ${targets.proteinG.roundToInt()} g   Carbs ${targets.carbG.roundToInt()} g   Fat ${targets.fatG.roundToInt()} g", style = MaterialTheme.typography.bodyMedium)
            Text(
                if (usingKatch) "Basis: Katch-McArdle (body fat ${trimPct(p.bodyFatPct!!)}%)"
                else "Basis: Mifflin-St Jeor (add body fat in your profile for a more accurate estimate)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Button(onClick = { onSave(Levels(activity, goal, protein, fat), targets) }, modifier = Modifier.fillMaxWidth()) {
        Text("Save new goal")
    }
    TextButton(onClick = onSwitch) { Text("Change method") }
}

// Calories from grams of protein, carbs and fat (4, 4 and 9 per gram), as text for the Calories box.
// A blank box counts as 0, as it does when saving. Null if any box can't be read as a number.
internal fun caloriesFromMacros(protein: String, carbs: String, fat: String): String? {
    if (listOf(protein, carbs, fat).any { isBadNumber(it) }) return null
    val p = parseNumber(protein) ?: 0.0
    val c = parseNumber(carbs) ?: 0.0
    val f = parseNumber(fat) ?: 0.0
    return (p * 4 + c * 4 + f * 9).roundToInt().toString()
}

@Composable
internal fun CustomReassess(
    calorie: Double?,
    proteinG: Double?,
    carbG: Double?,
    fatG: Double?,
    onSwitch: () -> Unit,
    onSave: (Double, Double, Double, Double) -> Unit
) {
    var calDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val calStr = calDraft ?: calorie?.roundToInt()?.toString().orEmpty()
    var proteinDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val proteinStr = proteinDraft ?: proteinG?.roundToInt()?.toString().orEmpty()
    var carbDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val carbStr = carbDraft ?: carbG?.roundToInt()?.toString().orEmpty()
    var fatDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val fatStr = fatDraft ?: fatG?.roundToInt()?.toString().orEmpty()

    Text("Custom (advanced)", style = MaterialTheme.typography.titleMedium)
    Text("Changing a macro updates the calories. You can still set the calories yourself afterwards.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    // Only a macro edit recalculates, so typed calories stay until the next one.
    fun updateCalories(protein: String = proteinStr, carbs: String = carbStr, fat: String = fatStr) {
        caloriesFromMacros(protein, carbs, fat)?.let { calDraft = it }
    }

    NumField(calStr, { calDraft = it }, "Calories")
    NumField(proteinStr, { proteinDraft = it; updateCalories(protein = it) }, "Protein (g)")
    NumField(carbStr, { carbDraft = it; updateCalories(carbs = it) }, "Carbs (g)")
    NumField(fatStr, { fatDraft = it; updateCalories(fat = it) }, "Fat (g)")

    Button(
        onClick = {
            onSave(
                parseNumber(calStr) ?: 0.0,
                parseNumber(proteinStr) ?: 0.0,
                parseNumber(carbStr) ?: 0.0,
                parseNumber(fatStr) ?: 0.0
            )
        },
        enabled = listOf(calStr, proteinStr, carbStr, fatStr).none { isBadNumber(it) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Save new goal")
    }
    TextButton(onClick = onSwitch) { Text("Change method") }
}

@Composable
private fun <T> ChipGroup(label: String, options: List<T>, selected: T, labelOf: (T) -> String, onSelect: (T) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            TrackerChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(labelOf(option)) })
        }
    }
}

@Composable
private fun NumField(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = isBadNumber(value),
        supportingText = numberError(value),
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
