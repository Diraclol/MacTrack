package com.dirac.mactrack.ui.common

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.dirac.mactrack.data.entity.isValidWeightKg

internal fun parseWeightKg(text: String): Double? =
    parseNumber(text, grouping = false)?.takeIf(::isValidWeightKg)

internal const val WEIGHT_ERROR = "Enter a weight from 20 to 500 kg."

private val plainNumber = Regex("""(\d+\.?\d*|\.\d+)(E-?\d+)?""")
private val groupedNumber = Regex("""[1-9]\d{0,2}([, \u00A0\u202F])\d{3}(\1\d{3})*(\.\d*)?""")
private val dotGroupedNumber = Regex("""[1-9]\d{0,2}(\.\d{3})+,\d+""")

// Reads a typed amount: 2200, 2,200, 2 200, 12.5 and 12,5 all work. A comma before exactly three
// digits separates thousands, any other comma is a decimal point. Set `grouping = false` where
// thousands make no sense (a weight of 64,500 is 64.5 kg). Null when it isn't a number of zero or more.
internal fun parseNumber(text: String, grouping: Boolean = true): Double? {
    val typed = text.trim()
    val normal = when {
        grouping && groupedNumber.matches(typed) -> typed.filter { it.isDigit() || it == '.' }
        grouping && dotGroupedNumber.matches(typed) -> typed.replace(".", "").replace(',', '.')
        else -> typed.replace(',', '.')
    }
    if (!plainNumber.matches(normal)) return null
    return normal.toDoubleOrNull()?.takeIf { it.isFinite() }
}

// Something was typed, but it can't be read. Forms block saving on this instead of storing a zero.
internal fun isBadNumber(text: String, grouping: Boolean = true): Boolean =
    text.isNotBlank() && parseNumber(text, grouping) == null

// The message under a number field that can't be read, for a text field's `supportingText`.
internal fun numberError(text: String, grouping: Boolean = true): (@Composable () -> Unit)? =
    if (isBadNumber(text, grouping)) ({ Text("Enter a number, like 12.5") }) else null
