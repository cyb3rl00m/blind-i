package io.github.cyb3rl00m.blindi.feature.dashboard

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.device.AuditState
import io.github.cyb3rl00m.blindi.core.model.Assessment
import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.BlindiMark
import io.github.cyb3rl00m.blindi.core.ui.FindingRow
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.color
import io.github.cyb3rl00m.blindi.core.ui.label
import io.github.cyb3rl00m.blindi.core.ui.rememberFindingActionHandler
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun DashboardRoute(onOpenSecurity: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: DashboardViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    DashboardScreen(state, onScan = viewModel::scan, onOpenSecurity = onOpenSecurity, modifier = modifier)
}

@Composable
fun DashboardScreen(
    state: AuditState,
    onScan: () -> Unit,
    onOpenSecurity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(setOf<String>()) }
    val onAction = rememberFindingActionHandler()
    val audit = state.audit
    val attention = audit?.findings.orEmpty().filter {
        it.assessment == Assessment.WARNING || it.assessment == Assessment.CRITICAL
    }

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item { Brand() }
        item { ScorePanel() }

        if (audit != null) {
            item { Summary(audit) }
            item {
                Column {
                    SectionLabel("Device")
                    Text(
                        "${audit.device.manufacturer} ${audit.device.model}".trim(),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "Android ${audit.device.androidRelease} · API ${audit.device.sdkInt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlindiColors.TextSecondary,
                    )
                }
            }
            item { SectionLabel("Needs attention") }
            if (attention.isEmpty()) {
                item {
                    Text(
                        "None of the checks BLIND-I can run today raised a warning. " +
                            "This is not a guarantee that the device is private or secure.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlindiColors.TextSecondary,
                    )
                }
            }
            items(attention, key = { it.id }) { finding ->
                Column {
                    FindingRow(
                        finding = finding,
                        expanded = finding.id in expanded,
                        onToggle = { expanded = if (finding.id in expanded) expanded - finding.id else expanded + finding.id },
                        onAction = onAction,
                    )
                    BlindiDivider()
                }
            }
            item {
                TextButton(onClick = onOpenSecurity, modifier = Modifier.padding(top = 4.dp)) {
                    Text("All ${audit.findings.size} checks in Security")
                }
            }
        }

        item { ScanControls(state, onScan) }
    }
}

@Composable
private fun Brand() {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BlindiMark(height = 22.dp)
            Spacer(Modifier.width(12.dp))
            Text("BLIND-I", style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 4.sp))
        }
        Spacer(Modifier.height(6.dp))
        Text("Your phone. Your privacy. Your rules.", style = MaterialTheme.typography.bodySmall, color = BlindiColors.TextSecondary)
    }
}

@Composable
private fun ScorePanel() {
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, BlindiColors.Border, MaterialTheme.shapes.small)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PRIVACY SCORE", style = MonoLabel, color = BlindiColors.TextSecondary, modifier = Modifier.weight(1f))
            Text("PLANNED · PHASE 2", style = MonoLabel, color = BlindiColors.TextSecondary)
        }
        Text("—", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(vertical = 4.dp))
        Text(
            "Not calculated yet. The score will only count checks BLIND-I can verify on this device, " +
                "and will show how every point was earned or lost.",
            style = MaterialTheme.typography.bodySmall,
            color = BlindiColors.TextSecondary,
        )
    }
}

@Composable
private fun Summary(audit: DeviceAudit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf(Assessment.GOOD, Assessment.WARNING, Assessment.CRITICAL, Assessment.INFO).forEach { assessment ->
            Column {
                Text(
                    audit.count(assessment).toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (audit.count(assessment) == 0) BlindiColors.TextSecondary else assessment.color(),
                )
                Text(assessment.label().uppercase(), style = MonoLabel, color = BlindiColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun ScanControls(state: AuditState, onScan: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 32.dp)) {
        state.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = BlindiColors.Critical)
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = onScan,
            enabled = !state.scanning,
            modifier = Modifier.fillMaxWidth().testTag("scan_button"),
        ) {
            if (state.scanning) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Scanning")
            } else {
                Text(if (state.audit == null) "Scan device" else "Scan again")
            }
        }
        state.audit?.let {
            Text(
                "Last scan ${formatTime(it.scannedAtEpochMillis)} · nothing leaves this device",
                style = MaterialTheme.typography.bodySmall,
                color = BlindiColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

private fun formatTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(timeFormat)
