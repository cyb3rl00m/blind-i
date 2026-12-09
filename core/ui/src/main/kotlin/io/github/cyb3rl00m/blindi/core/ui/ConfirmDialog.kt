package io.github.cyb3rl00m.blindi.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors

/** One labelled paragraph inside a confirmation. */
data class ConfirmSection(val label: String, val text: String)

/**
 * Informed-consent dialog used before every device change. When [acknowledgement] is set,
 * the confirm button stays disabled until the user ticks it.
 */
@Composable
fun ConfirmDialog(
    title: String,
    sections: List<ConfirmSection>,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    acknowledgement: String? = null,
) {
    var acknowledged by remember { mutableStateOf(acknowledgement == null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BlindiColors.SurfaceElevated,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                sections.forEach { section ->
                    Text(section.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    Note(section.text)
                }
                if (acknowledgement != null) {
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = acknowledged, onCheckedChange = { acknowledged = it })
                        Text(acknowledgement, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm, enabled = acknowledged) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
