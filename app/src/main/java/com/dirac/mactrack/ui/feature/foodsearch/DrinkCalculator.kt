package com.dirac.mactrack.ui.feature.foodsearch

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dirac.mactrack.ui.common.isBadNumber
import com.dirac.mactrack.ui.common.numberError
import com.dirac.mactrack.ui.common.parseNumber
import kotlin.math.roundToInt

private const val ALCOHOL_G_PER_ML = 0.789
private const val ALCOHOL_KCAL_PER_G = 7.0
private const val CARB_KCAL_PER_G = 4.0

internal data class Drink(val alcoholG: Double, val carbG: Double) {
    val kcal: Double get() = alcoholG * ALCOHOL_KCAL_PER_G + carbG * CARB_KCAL_PER_G
}

private fun isValidVolume(ml: Double) = ml > 0.0
private fun isValidStrength(abv: Double) = abv > 0.0 && abv <= 100.0

// A strength never has thousands, so 12,500 means 12.5.
private fun parseStrength(text: String) = parseNumber(text, grouping = false)

// The drink the typed text describes, or null when it can't be logged. Blank carbs count as zero.
internal fun readDrink(volume: String, strength: String, carbs: String): Drink? {
    val ml = parseNumber(volume)?.takeIf(::isValidVolume) ?: return null
    val abv = parseStrength(strength)?.takeIf(::isValidStrength) ?: return null
    if (isBadNumber(carbs)) return null
    return Drink(alcoholG = ml * abv / 100 * ALCOHOL_G_PER_ML, carbG = parseNumber(carbs) ?: 0.0)
}

// Range messages for numbers that can be read. Unreadable text gets the shared `numberError` instead.
internal fun volumeRangeError(text: String): String? =
    parseNumber(text)?.let { if (isValidVolume(it)) null else "Enter a volume above 0" }

internal fun strengthRangeError(text: String): String? =
    parseStrength(text)?.let { if (isValidStrength(it)) null else "Enter a strength above 0 and up to 100" }

private class DrinkPreset(val label: String, val volumeMl: String, val abv: String)

private val PRESETS = listOf(
    DrinkPreset("Beer", "355", "5"),
    DrinkPreset("Wine", "150", "12"),
    DrinkPreset("Spirit", "45", "40")
)

// Works out a drink's calories from its size and strength. `onLog` gets the name, calories and carbs.
@Composable
internal fun DrinkCalculator(onLog: (String, Double, Double) -> Unit, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var volume by rememberSaveable { mutableStateOf("") }
    var strength by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    // Stays true after the tap: logging closes this screen, and a second tap must not log again.
    var submitted by remember { mutableStateOf(false) }
    val drink = readDrink(volume, strength, carbs)

    BackHandler(onBack = onClose)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Alcoholic drink", style = MaterialTheme.typography.titleMedium)
        Text(
            "Calories from alcohol and carbs, logged as a one-off entry for the selected day.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onClose) { Text("Back to quick add") }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PRESETS.forEach { preset ->
                OutlinedButton(
                    onClick = { volume = preset.volumeMl; strength = preset.abv },
                    modifier = Modifier.weight(1f)
                ) { Text(preset.label) }
            }
        }
        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Name (optional)") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(), singleLine = true
        )
        DrinkNumberField("Volume (ml)", volume, { volume = it }, volumeRangeError(volume))
        DrinkNumberField("Strength (% ABV)", strength, { strength = it }, strengthRangeError(strength), grouping = false)
        DrinkNumberField("Carbs (g, optional)", carbs, { carbs = it })
        if (drink == null) {
            Text("Enter a volume and strength to see the calories.", style = MaterialTheme.typography.bodySmall)
        } else {
            Text("Alcohol: ${"%.1f".format(drink.alcoholG)} g", style = MaterialTheme.typography.bodySmall)
            Text("Total: ${drink.kcal.roundToInt()} kcal", style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                if (drink != null && !submitted) {
                    submitted = true
                    onLog(name.ifBlank { "Drink" }, drink.kcal, drink.carbG)
                }
            },
            enabled = drink != null && !submitted,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add to food log")
        }
    }
}

@Composable
private fun DrinkNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    rangeError: String? = null,
    grouping: Boolean = true
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange,
        label = { Text(label) },
        isError = rangeError != null || isBadNumber(value, grouping),
        supportingText = rangeError?.let { { Text(it) } } ?: numberError(value, grouping),
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(), singleLine = true
    )
}
