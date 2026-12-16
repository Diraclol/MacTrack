package com.dirac.mactrack.ui.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dirac.mactrack.ui.theme.DashboardLayout
import com.dirac.mactrack.ui.theme.DashboardSection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardCustomization(
    layout: DashboardLayout,
    onDismiss: () -> Unit,
    onSave: (DashboardLayout) -> Unit
) {
    var draft by remember(layout) { mutableStateOf(layout) }

    fun move(section: DashboardSection, offset: Int) {
        val index = draft.order.indexOf(section)
        val destination = index + offset
        if (index < 0 || destination !in draft.order.indices) return
        draft = draft.copy(order = draft.order.toMutableList().apply { add(destination, removeAt(index)) })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Customize Dashboard", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text("Today stays at the top.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            draft.order.forEachIndexed { index, section ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(section.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    IconButton(enabled = index > 0, onClick = { move(section, -1) }) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move ${section.label} up")
                    }
                    IconButton(enabled = index < draft.order.lastIndex, onClick = { move(section, 1) }) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move ${section.label} down")
                    }
                    Switch(
                        checked = section !in draft.hidden,
                        onCheckedChange = { visible ->
                            draft = draft.copy(hidden = if (visible) draft.hidden - section else draft.hidden + section)
                        },
                        modifier = Modifier.semantics { contentDescription = "Show ${section.label}" }
                    )
                }
            }
            Row(Modifier.align(Alignment.End).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(onClick = { onSave(draft) }, enabled = draft != layout) { Text("Save") }
            }
        }
    }
}

@Composable
internal fun DashboardSectionHeader(title: String, linkLabel: String, onSeeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
        TextButton(onClick = onSeeAll, modifier = Modifier.semantics { contentDescription = linkLabel }) {
            Text("See all")
        }
    }
}
