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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.painterResource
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
import io.github.cyb3rl00m.blindi.core.apps.PrivacyScore
import io.github.cyb3rl00m.blindi.core.apps.SensitivePermissions
import io.github.cyb3rl00m.blindi.core.model.AppInventory
import io.github.cyb3rl00m.blindi.core.model.Assessment
import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.BlindiMark
import io.github.cyb3rl00m.blindi.core.ui.FindingRow
import io.github.cyb3rl00m.blindi.core.ui.HubRow
import io.github.cyb3rl00m.blindi.core.ui.Note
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
fun DashboardRoute(
    onOpenSecurity: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenTrackers: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    statusRow: @Composable () -> Unit = {},
) {
    val viewModel: DashboardViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    DashboardScreen(state, viewModel::scan, onOpenSecurity, onOpenReport, onOpenApps, onOpenPermissions, onOpenTrackers, onOpenSettings, modifier, statusRow)
}

@Composable
fun DashboardScreen(
    state: DashboardState,
    onScan: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenTrackers: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    statusRow: @Composable () -> Unit = {},
) {
    var expanded by remember { mutableStateOf(setOf<String>()) }
    val onAction = rememberFindingActionHandler()
    val audit = state.device.audit
    val inventory = state.apps.inventory
    val attention = audit?.findings.orEmpty().filter {
        it.assessment == Assessment.WARNING || it.assessment == Assessment.CRITICAL
    }

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item { Brand(onOpenSettings) }
        item { statusRow() }
        item { ScorePanel(state.score, state.scanning, onOpenReport) }

        if (audit != null) {
            item { Summary(audit) }
            item {
                Column {
                    SectionLabel("Device")
                    Text("${audit.device.manufacturer} ${audit.device.model}".trim(), style = MaterialTheme.typography.titleSmall)
                    Note("Android ${audit.device.androidRelease} · API ${audit.device.sdkInt}" + (inventory?.let { " · ${it.vendor.displayName}" } ?: ""))
                }
            }
        }
        if (inventory != null) {
            item { AppsSummary(inventory, onOpenApps, onOpenPermissions, onOpenTrackers) }
        }
        if (audit != null) {
            item { SectionLabel("Needs attention") }
            if (attention.isEmpty()) {
                item {
                    Note("None of the device checks BLIND-I can run raised a warning. This is not a guarantee that the device is private or secure.")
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
                    Text("All ${audit.findings.size} device security checks")
                }
            }
        }

        item { ScanControls(state, onScan) }
    }
}

@Composable
private fun Brand(onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BlindiMark(height = 22.dp)
            Spacer(Modifier.width(12.dp))
            Text("BLIND-I", style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 4.sp), modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("open_settings")) {
                Icon(painterResource(io.github.cyb3rl00m.blindi.core.ui.R.drawable.ic_gear), contentDescription = "Settings")
            }
        }
        Spacer(Modifier.height(6.dp))
        Note("Your phone. Your privacy. Your rules.")
    }
}

@Composable
private fun ScorePanel(score: PrivacyScore, scanning: Boolean, onOpenReport: () -> Unit) {
    val value = score.value
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, BlindiColors.Border, MaterialTheme.shapes.small)
            .padding(16.dp),
    ) {
        Text("PRIVACY SCORE", style = MonoLabel, color = BlindiColors.TextSecondary)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value?.toString() ?: "—",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(vertical = 4.dp).testTag("score_value"),
            )
            if (value != null) {
                Text(
                    " / 100",
                    style = MaterialTheme.typography.titleMedium,
                    color = BlindiColors.TextSecondary,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
        }
        val counted = score.components.count { it.included }
        Note(
            when {
                value == null && scanning -> "Scanning…"
                value == null -> "Nothing could be verified yet. Run a scan."
                else -> "${score.earned} of ${score.max} points from $counted of ${score.components.size} checks. " +
                    "Checks BLIND-I cannot verify are left out, not counted as good."
            },
        )
        TextButton(onClick = onOpenReport, modifier = Modifier.padding(top = 4.dp)) { Text("How this score is calculated") }
    }
}

@Composable
private fun Summary(audit: DeviceAudit) {
    Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(Assessment.GOOD, Assessment.WARNING, Assessment.CRITICAL, Assessment.INFO).forEach { assessment ->
            Column {
                val count = audit.count(assessment)
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (count == 0) BlindiColors.TextSecondary else assessment.color(),
                )
                Text(assessment.label().uppercase(), style = MonoLabel, color = BlindiColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun AppsSummary(inventory: AppInventory, onOpenApps: () -> Unit, onOpenPermissions: () -> Unit, onOpenTrackers: () -> Unit) {
    val user = inventory.apps.filter { !it.isSystem && it.installedForUser }
    Column {
        SectionLabel("Apps")
        if (!inventory.fullVisibility) Note("Android limited package visibility, so this list may be incomplete.", color = BlindiColors.Warning)
        HubRow("Installed apps", "${user.size} installed by you · ${inventory.apps.size} packages in total", onOpenApps)
        HubRow(
            "Trackers",
            "${user.count { it.hasProfilingTrackers }} of your apps contain known advertising or analytics SDKs",
            onOpenTrackers,
        )
        HubRow(
            "Permissions",
            "${user.count { SensitivePermissions.excessiveReasons(it).isNotEmpty() }} of your apps hold broad access",
            onOpenPermissions,
        )
    }
}

@Composable
private fun ScanControls(state: DashboardState, onScan: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 32.dp)) {
        listOfNotNull(state.device.error, state.apps.error).forEach {
            Note(it, color = BlindiColors.Critical)
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(onClick = onScan, enabled = !state.scanning, modifier = Modifier.fillMaxWidth().testTag("scan_button")) {
            if (state.scanning) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Scanning")
            } else {
                Text(if (state.device.audit == null) "Scan device" else "Scan again")
            }
        }
        state.device.audit?.let {
            Note("Last scan ${formatTime(it.scannedAtEpochMillis)} · nothing leaves this device", Modifier.padding(top = 8.dp))
        }
    }
}

private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

internal fun formatTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(timeFormat)
