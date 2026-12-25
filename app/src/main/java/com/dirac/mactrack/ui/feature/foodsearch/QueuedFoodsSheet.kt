package com.dirac.mactrack.ui.feature.foodsearch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.data.cart.CartItem
import com.dirac.mactrack.data.food.FoodDetail
import com.dirac.mactrack.data.food.Nutrients
import com.dirac.mactrack.data.food.PortionUnit
import com.dirac.mactrack.data.food.withFavoriteUnits
import com.dirac.mactrack.ui.common.NumberPad
import com.dirac.mactrack.ui.common.PadAction
import com.dirac.mactrack.ui.common.PortionPadState
import com.dirac.mactrack.ui.common.displayPortionAmount
import com.dirac.mactrack.ui.theme.CalorieColor
import com.dirac.mactrack.ui.theme.CarbColor
import com.dirac.mactrack.ui.theme.FatColor
import com.dirac.mactrack.ui.theme.ProteinColor
import com.dirac.mactrack.ui.theme.ThemeViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueuedFoodsSheet(
    items: List<CartItem>,
    destination: String,
    remaining: Nutrients?,
    hasDayNutrition: Boolean,
    canLog: Boolean,
    logging: Boolean,
    onDismiss: () -> Unit,
    onRemove: (String) -> Unit,
    onUpdate: (String, Double, PortionUnit, Boolean) -> Unit,
    onLog: () -> Unit
) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = items.firstOrNull { it.id == editingId }
    val isLogging by rememberUpdatedState(logging)
    val queuedNutrition = remember(items) { items.fold(Nutrients.ZERO) { total, item -> total + item.nutrients } }
    val balances = remember(items, remaining) {
        remaining?.let { startingBalance ->
            items.runningFold(startingBalance) { balance, item -> balance + item.nutrients * -1.0 }
                .drop(1)
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || !isLogging }
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        if (editing != null) {
            QueuedPortionEditor(
                item = editing,
                onCancel = { editingId = null },
                onSave = { amount, unit, exact ->
                    onUpdate(editing.id, amount, unit, exact)
                    editingId = null
                }
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text("Queued foods", style = MaterialTheme.typography.titleLarge)
                    Text(destination, style = MaterialTheme.typography.labelLarge)
                }
                if (items.isEmpty()) {
                    Text("No foods queued.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Queue totals", style = MaterialTheme.typography.titleSmall)
                                QueueNutrition(queuedNutrition)
                                val afterQueue = balances?.lastOrNull()
                                if (afterQueue != null) {
                                    Text("After logging the queue", style = MaterialTheme.typography.titleSmall)
                                    QueueNutrition(afterQueue, showBalance = true)
                                    Text(
                                        "Each row shows the balance after that food and the ones above it.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else if (hasDayNutrition) {
                                    Text(
                                        "No nutrition goal for this day.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${displayPortionAmount(item.amount)} ${item.unitLabel} · ${item.nutrients.kcal.roundToInt()} cal",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { editingId = item.id }, enabled = !logging) {
                                        Text("Edit")
                                    }
                                    IconButton(onClick = { onRemove(item.id) }, enabled = !logging) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove ${item.name}")
                                    }
                                }
                                balances?.get(index)?.let { balance ->
                                    QueueMetrics(
                                        nutrients = balance,
                                        showBalance = true,
                                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, enabled = !logging) { Text("Back to search") }
                    if (items.isNotEmpty()) {
                        Button(onClick = onLog, enabled = canLog) {
                            Text(if (logging) "Logging…" else "Log ${items.size}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueuedPortionEditor(
    item: CartItem,
    onCancel: () -> Unit,
    onSave: (Double, PortionUnit, Boolean) -> Unit
) {
    val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
    val favorites by themeViewModel.favoriteUnits.collectAsState()
    val units = remember(item, favorites) {
        FoodDetail(item.name, item.units, item.unitLabel, item.amount)
            .withFavoriteUnits(favorites).units
    }
    val pad = rememberSaveable(item.id, saver = PortionPadState.Saver) { PortionPadState(item.amount) }
    var unitLabel by rememberSaveable(item.id) { mutableStateOf(item.unitLabel) }
    val unit = units.first { it.label == unitLabel }
    val amount = pad.amountFor(unit)
    val preview = amount?.let { item.withPortion(it, unit, pad.keepExactQuantity).nutrients } ?: Nutrients.ZERO

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(item.name, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
        QueueNutrition(preview, Modifier.padding(horizontal = 16.dp))
        NumberPad(
            value = pad.value,
            replaceOnInput = pad.replaceOnInput,
            onValueChange = pad::changeValue,
            entryMode = pad.mode,
            onEntryModeSelect = pad::selectMode,
            servingPreview = pad.servingPreview(unit),
            units = units.map { it.label },
            selectedUnit = unitLabel,
            onUnitSelect = { unitLabel = it },
            actions = listOf(
                PadAction("Cancel", onClick = onCancel),
                PadAction("Save", onClick = { amount?.let { onSave(it, unit, pad.keepExactQuantity) } },
                    primary = true, enabled = amount != null)
            )
        )
    }
}

@Composable
private fun QueueNutrition(nutrients: Nutrients, modifier: Modifier = Modifier, showBalance: Boolean = false) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium
    ) {
        QueueMetrics(nutrients, showBalance, Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
    }
}

@Composable
private fun QueueMetrics(nutrients: Nutrients, showBalance: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        QueueNutrient("Calories", nutrients.kcal, if (showBalance) " kcal" else "", CalorieColor, showBalance, Modifier.weight(1f))
        QueueNutrient("Protein", nutrients.protein, " g", ProteinColor, showBalance, Modifier.weight(1f))
        QueueNutrient("Carbs", nutrients.carb, " g", CarbColor, showBalance, Modifier.weight(1f))
        QueueNutrient("Fat", nutrients.fat, " g", FatColor, showBalance, Modifier.weight(1f))
    }
}

@Composable
private fun QueueNutrient(
    label: String, amount: Double, unit: String, color: Color, showBalance: Boolean, modifier: Modifier
) {
    val value = amount.roundToInt()
    val text = when {
        !showBalance -> "$value$unit"
        value < 0 -> "${-value.toLong()}$unit over"
        else -> "$value$unit left"
    }
    Column(modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(5.dp).background(color, CircleShape))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text,
            style = if (showBalance) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
