package com.dirac.mactrack.ui.common

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier

internal class DeleteRequest(
    val name: String,
    val loadUsage: (suspend () -> List<String>)? = null,
    val delete: () -> Unit
)

@Composable
internal fun DeleteConfirmation(request: DeleteRequest, onDismiss: () -> Unit) {
    val usage by produceState<List<String>?>(null, request) {
        value = request.loadUsage?.invoke().orEmpty()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"${request.name}\"?") },
        text = {
            Text(
                usage?.let(::deleteMessage) ?: "Checking recipes and meals…",
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            TextButton(
                enabled = usage != null,
                onClick = {
                    onDismiss()
                    request.delete()
                }
            ) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}

private fun deleteMessage(usage: List<String>) = buildString {
    if (usage.isNotEmpty()) {
        appendLine("These will lose this ingredient and its calories:")
        appendLine()
        usage.take(3).forEach { appendLine("• $it") }
        if (usage.size > 3) appendLine("and ${usage.size - 3} more")
        appendLine()
    }
    append("Past Food Log entries will stay the same.")
}
