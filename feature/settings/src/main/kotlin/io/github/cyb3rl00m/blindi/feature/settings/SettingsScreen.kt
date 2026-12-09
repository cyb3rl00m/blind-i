package io.github.cyb3rl00m.blindi.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.database.OperationHistoryRepository
import io.github.cyb3rl00m.blindi.core.device.AppSelfInfo
import io.github.cyb3rl00m.blindi.core.device.AppSelfInspector
import io.github.cyb3rl00m.blindi.core.model.OperationRecord
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.InfoRow
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.apps.PackageOperations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    inspector: AppSelfInspector,
    history: OperationHistoryRepository,
    private val operations: PackageOperations,
) : ViewModel() {
    val appInfo: AppSelfInfo = inspector.inspect()
    val history: StateFlow<List<OperationRecord>> =
        history.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun canUndo(record: OperationRecord) = operations.canUndo(record)

    fun undo(record: OperationRecord) {
        viewModelScope.launch { _message.value = operations.undo(record).message }
    }
}

private const val SOURCE_URL = "https://github.com/cyb3rl00m/blind-i"

private val principles = listOf(
    "No advertisements, analytics or telemetry",
    "No accounts and no cloud dependency",
    "No change to your device without your confirmation",
    "Every change is recorded and, where possible, reversible",
    "No privacy claim BLIND-I cannot back with evidence",
)

@Composable
fun SettingsRoute(onBack: () -> Unit, onRunSetup: () -> Unit, modifier: Modifier = Modifier, protection: @Composable () -> Unit = {}) {
    val viewModel: SettingsViewModel = hiltViewModel()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    SettingsScreen(viewModel.appInfo, history, message, viewModel::canUndo, viewModel::undo, onBack, onRunSetup, modifier, protection)
}

@Composable
fun SettingsScreen(
    appInfo: AppSelfInfo,
    history: List<OperationRecord>,
    message: String?,
    canUndo: (OperationRecord) -> Boolean,
    onUndo: (OperationRecord) -> Unit,
    onBack: () -> Unit,
    onRunSetup: () -> Unit,
    modifier: Modifier = Modifier,
    protection: @Composable () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item { SubScreenHeader("Settings", onBack, "About BLIND-I and what it has changed on this device.") }
        item { TextButton(onClick = onRunSetup) { Text("Run the setup again") } }

        item { SectionLabel("This app") }
        item {
            Column {
                InfoRow(
                    "Internet access",
                    if (appInfo.requestsInternet) {
                        "Requested. Used only for features you start yourself."
                    } else {
                        "Not requested. This build cannot open network connections."
                    },
                )
                BlindiDivider()
                InfoRow(
                    "Backups",
                    if (appInfo.backupAllowed) {
                        "Android backup is allowed for BLIND-I data."
                    } else {
                        "Disabled. BLIND-I data is excluded from Android backups and device transfers."
                    },
                )
                BlindiDivider()
                InfoRow("Permissions requested", appInfo.requestedPermissions.joinToString("\n").ifEmpty { "None" }, mono = true)
            }
        }

        item {
            Column {
                SectionLabel("Lock, protection and backup")
                protection()
            }
        }

        item {
            Column {
                SectionLabel("Change history")
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BlindiColors.TextSecondary) }
            }
        }
        if (history.isEmpty()) {
            item {
                Text(
                    "BLIND-I has not changed anything on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BlindiColors.TextSecondary,
                )
            }
        }
        items(history, key = { it.id }) { record ->
            Column {
                InfoRow(
                    "${record.action} · ${record.outcome}",
                    "${record.packageName}\n${formatDateTime(record.timestampEpochMillis)}\n${record.details}",
                )
                if (canUndo(record)) TextButton(onClick = { onUndo(record) }) { Text("Undo") }
                BlindiDivider()
            }
        }

        item { SectionLabel("Principles") }
        items(principles) { principle ->
            Text(principle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
        }

        item { SectionLabel("About") }
        item {
            Column {
                InfoRow("Version", appInfo.versionName)
                BlindiDivider()
                InfoRow("Package", appInfo.packageName, mono = true)
                BlindiDivider()
                InfoRow("License", "GNU General Public License v3.0. You may use, study, share and modify BLIND-I under its terms.")
                BlindiDivider()
                TextButton(onClick = { uriHandler.openUri(SOURCE_URL) }) { Text("Source code on GitHub") }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

private val dateTimeFormat: DateTimeFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)

private fun formatDateTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(dateTimeFormat)
