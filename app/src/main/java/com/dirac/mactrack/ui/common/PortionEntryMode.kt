package com.dirac.mactrack.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.listSaver
import com.dirac.mactrack.data.food.Nutrients
import com.dirac.mactrack.data.food.PortionUnit
import com.dirac.mactrack.data.food.portionAmountForTarget
import java.math.BigDecimal
import java.math.RoundingMode

internal enum class PortionEntryMode(val label: String, val targetUnit: String?) {
    Amount("Amount", null),
    Protein("Protein", "g protein"),
    Carbs("Carbs", "g carbs"),
    Fat("Fat", "g fat"),
    Calories("Calories", "kcal");

    fun valueIn(nutrients: Nutrients): Double? = when (this) {
        Amount -> null
        Protein -> nutrients.protein
        Carbs -> nutrients.carb
        Fat -> nutrients.fat
        Calories -> nutrients.kcal
    }
}

internal fun displayPortionAmount(amount: Double): String {
    if (!amount.isFinite()) return amount.toString()
    if (amount > 0.0 && amount < 0.005) return "<0.01"
    return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}

internal class PortionPadState(initialAmount: Double) {
    var mode by mutableStateOf(PortionEntryMode.Amount)
        private set
    var replaceOnInput by mutableStateOf(true)
        private set
    private var manualAmount by mutableStateOf(initialAmount)
    private var manualInput by mutableStateOf(displayPortionAmount(initialAmount))
    private var targetInput by mutableStateOf("")

    val value: String get() = if (mode == PortionEntryMode.Amount) manualInput else targetInput
    val isTarget: Boolean get() = mode != PortionEntryMode.Amount
    val keepExactQuantity: Boolean get() = isTarget || manualAmount != manualInput.toDoubleOrNull()

    companion object {
        // Save the exact amount separately from the rounded text shown on the pad.
        val Saver = listSaver<PortionPadState, Any>(
            save = { listOf(it.manualAmount, it.manualInput, it.targetInput, it.mode.name, it.replaceOnInput) },
            restore = {
                PortionPadState(it[0] as Double).apply {
                    manualInput = it[1] as String
                    targetInput = it[2] as String
                    mode = PortionEntryMode.valueOf(it[3] as String)
                    replaceOnInput = it[4] as Boolean
                }
            }
        )
    }

    fun selectMode(next: PortionEntryMode) {
        if (mode == next) return
        mode = next
        if (isTarget) targetInput = ""
        replaceOnInput = true
    }

    fun replaceNextInput() { replaceOnInput = true }

    fun changeValue(text: String) {
        if (isTarget) targetInput = text
        else {
            manualInput = text
            manualAmount = text.toDoubleOrNull() ?: 0.0
        }
        replaceOnInput = false
    }

    fun amountFor(unit: PortionUnit): Double? {
        if (!isTarget) return manualAmount.takeIf { it.isFinite() && it > 0.0 }
        val target = targetInput.toDoubleOrNull() ?: return null
        val perPortion = mode.valueIn(unit.per) ?: return null
        val amount = portionAmountForTarget(target, perPortion) ?: return null
        if (unit.grams?.let { !(it * amount).isFinite() } == true) return null
        val scaled = unit.per * amount
        val finite = with(scaled) {
            listOf(kcal, protein, carb, fat, fiber, sugar, satFat, sodium, potassium, cholesterol, caffeine)
                .all(Double::isFinite)
        }
        if (!finite) return null
        return amount
    }

    fun servingPreview(unit: PortionUnit): String? {
        if (!isTarget) return null
        val perPortion = mode.valueIn(unit.per) ?: return null
        if (!perPortion.isFinite() || perPortion <= 0.0) return "This portion has no ${mode.label.lowercase()}."
        if (targetInput.isBlank()) return "Enter a target to calculate the serving."
        val amount = amountFor(unit) ?: return "Enter a valid target above zero."
        return "Calculated serving: ${displayPortionAmount(amount)} ${unit.label}"
    }
}
