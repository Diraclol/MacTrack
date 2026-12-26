package com.dirac.mactrack.ui.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.data.session.SelectedDayPolicy
import com.dirac.mactrack.ui.common.hourLabel
import com.dirac.mactrack.ui.theme.Spacing
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal data class LogSlot(val date: LocalDate, val hour: Int)

// Today and the current hour, for the "Now" button. Refreshes the store's today first, so just after
// midnight the new hour is never paired with yesterday's date. WAIT leaves the viewed day alone.
internal fun LogDateStore.currentSlot(time: () -> LocalTime = LocalTime::now): LogSlot {
    refreshToday(SelectedDayPolicy.WAIT)
    return LogSlot(today.value, time().hour)
}

@Composable
internal fun FoodLogSelectionBar(
    count: Int,
    busy: Boolean,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRemove: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.xs)) {
            Text("$count selected", modifier = Modifier.padding(horizontal = Spacing.sm))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val canAct = count > 0 && !busy
                TextButton(onClick = onCopy, enabled = canAct) { Text("Copy") }
                TextButton(onClick = onMove, enabled = canAct) { Text("Move") }
                TextButton(onClick = onRemove, enabled = canAct) { Text("Remove") }
                TextButton(onClick = onCancel, enabled = !busy) { Text("Cancel") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FoodLogDestinationDialog(
    action: String,
    initialDate: LocalDate,
    now: () -> LogSlot,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, Int?) -> Unit
) {
    var date by remember { mutableStateOf(initialDate) }
    var hour by remember { mutableStateOf<Int?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showHours by remember { mutableStateOf(false) }
    if (showDatePicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.toEpochDay() * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                    picker.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / 86_400_000L) }
                    showDatePicker = false
                }) { Text("Choose date") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = picker) }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("$action entries") },
            text = {
                Column {
                    // Only fills in the choices below; nothing changes until the user confirms.
                    OutlinedButton(onClick = {
                        val slot = now()
                        date = slot.date
                        hour = slot.hour
                    }) { Text("Now") }
                    Text("Date")
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Text(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
                    }
                    Text("Time")
                    Box {
                        OutlinedButton(onClick = { showHours = true }) {
                            Text(hour?.let(::hourLabel) ?: "Keep original times")
                        }
                        DropdownMenu(
                            expanded = showHours,
                            onDismissRequest = { showHours = false },
                            modifier = Modifier.heightIn(max = 280.dp)
                        ) {
                            DropdownMenuItem(text = { Text("Keep original times") }, onClick = {
                                hour = null
                                showHours = false
                            })
                            for (choice in 0..23) {
                                DropdownMenuItem(text = { Text(hourLabel(choice)) }, onClick = {
                                    hour = choice
                                    showHours = false
                                })
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onConfirm(date, hour) }) { Text(action) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    }
}
