package io.github.cyb3rl00m.blindi.feature.privacy

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.apps.Outcome
import io.github.cyb3rl00m.blindi.core.apps.PackageAction
import io.github.cyb3rl00m.blindi.core.apps.PackageOperations
import io.github.cyb3rl00m.blindi.core.apps.PlanAction
import io.github.cyb3rl00m.blindi.core.apps.PlanItem
import io.github.cyb3rl00m.blindi.core.apps.PrivacyProfile
import io.github.cyb3rl00m.blindi.core.apps.ProfilePlan
import io.github.cyb3rl00m.blindi.core.apps.ProfilePlanner
import io.github.cyb3rl00m.blindi.core.apps.ManualTarget
import io.github.cyb3rl00m.blindi.core.apps.Reversibility
import io.github.cyb3rl00m.blindi.core.database.OperationHistoryRepository
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedCommands
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.openAppDetails
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.tryStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class ItemResult(val title: String, val outcome: Outcome, val message: String)

@HiltViewModel
class ProfilesViewModel @Inject constructor(
    private val apps: AppInventoryRepository,
    private val device: DeviceAuditRepository,
    private val gateway: PrivilegedGateway,
    private val operations: PackageOperations,
    private val history: OperationHistoryRepository,
    private val clock: Clock,
) : ViewModel() {
    val inventory = apps.state
    val audit = device.state
    val shizuku: StateFlow<ShizukuStatus> = gateway.status

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()
    private val _results = MutableStateFlow<List<ItemResult>>(emptyList())
    val results: StateFlow<List<ItemResult>> = _results.asStateFlow()

    init {
        gateway.refreshStatus()
        if (apps.state.value.inventory == null) viewModelScope.launch { apps.refresh() }
        if (device.state.value.audit == null) viewModelScope.launch { device.refresh() }
    }

    fun plan(profile: PrivacyProfile): ProfilePlan? = apps.state.value.inventory?.let {
        ProfilePlanner.plan(profile, it, device.state.value.audit, gateway.status.value is ShizukuStatus.Ready, Build.VERSION.SDK_INT)
    }

    /** Applies the selected changes one by one. Each change is verified and recorded by its own operation. */
    fun apply(items: List<PlanItem>) {
        if (_running.value) return
        viewModelScope.launch {
            _running.value = true
            _results.value = emptyList()
            for (item in items) {
                val result = when (val action = item.action) {
                    is PlanAction.DisablePackage -> operations.perform(action.packageName, PackageAction.DISABLE)
                        .let { ItemResult(item.title, it.outcome, it.message) }
                    is PlanAction.SetPrivateDns -> {
                        val r = gateway.setPrivateDns(PrivilegedCommands.PrivateDnsMode.HOSTNAME, action.hostname)
                        val outcome = if (r.success) Outcome.SUCCESS else Outcome.FAILED
                        history.record(
                            clock.millis(), "android.settings", "PRIVATE_DNS", outcome.name,
                            "Profile change · ${action.hostname}\n${r.output.take(300)}\nTo undo: Privacy → Private DNS.",
                        )
                        ItemResult(item.title, outcome, if (r.success) "Private DNS set." else "Failed: ${r.output}")
                    }
                    is PlanAction.Manual -> continue
                }
                _results.value = _results.value + result
            }
            device.refresh()
            _running.value = false
        }
    }
}

@Composable
fun ProfilesRoute(onBack: () -> Unit, onOpenDnsFilter: () -> Unit, onOpenAlternative: (String) -> Unit, onOpenShizuku: () -> Unit) {
    val viewModel: ProfilesViewModel = hiltViewModel()
    val inventory by viewModel.inventory.collectAsStateWithLifecycle()
    val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var profile by remember { mutableStateOf(PrivacyProfile.BALANCED) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf(false) }
    val plan = remember(profile, inventory.inventory, shizuku) { viewModel.plan(profile) }
    LaunchedEffect(plan) { selected = plan?.changes?.filter { it.preselected }?.map { it.id }?.toSet().orEmpty() }

    fun openManual(item: PlanItem) {
        val action = item.action as? PlanAction.Manual ?: return
        when (action.where) {
            ManualTarget.APP_PERMISSIONS -> action.packageName?.let(context::openAppDetails)
            ManualTarget.DNS_FILTER -> onOpenDnsFilter()
            ManualTarget.SECURITY_SETTINGS -> context.tryStart(Intent(Settings.ACTION_SECURITY_SETTINGS))
            ManualTarget.DEVELOPER_SETTINGS -> context.tryStart(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            ManualTarget.ALTERNATIVE -> action.packageName?.let(onOpenAlternative)
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            SubScreenHeader(
                "Privacy profiles", onBack,
                "A plan built for this phone. Review every change; nothing is applied until you confirm.",
            )
        }
        item {
            Column {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrivacyProfile.entries.forEach { p -> FilterChip(selected = p == profile, onClick = { profile = p }, label = { Text(p.title) }) }
                }
                Note(profile.summary, Modifier.padding(top = 8.dp))
                inventory.inventory?.let { Note("Built for: ${it.vendor.displayName}.") }
                if (shizuku !is ShizukuStatus.Ready) {
                    TextButton(onClick = onOpenShizuku) { Text("Connect Shizuku to let BLIND-I apply changes") }
                }
            }
        }
        if (plan == null) {
            item { Note(if (inventory.scanning) "Scanning…" else "Run a scan first.") }
        } else {
            section("Changes BLIND-I can apply · ${plan.changes.size}", plan.changes) { item ->
                Row(Modifier.fillMaxWidth().clickable {
                    selected = if (item.id in selected) selected - item.id else selected + item.id
                }, verticalAlignment = Alignment.Top) {
                    Checkbox(checked = item.id in selected, onCheckedChange = { on -> selected = if (on) selected + item.id else selected - item.id })
                    PlanText(item)
                }
            }
            section("Needs Shizuku or a newer Android · ${plan.unsupported.size}", plan.unsupported) { item ->
                Column { PlanText(item); Note(item.unsupportedReason.orEmpty(), color = BlindiColors.Warning) }
            }
            section("Recommendations you carry out · ${plan.manual.size}", plan.manual) { item ->
                Column { PlanText(item); TextButton(onClick = { openManual(item) }) { Text("Open") } }
            }
            item {
                Column(Modifier.padding(vertical = 16.dp)) {
                    OutlinedButton(onClick = { confirm = true }, enabled = !running && selected.isNotEmpty()) {
                        Text(if (running) "Applying…" else "Review and apply ${selected.size} change${if (selected.size == 1) "" else "s"}")
                    }
                    Note("Every change is recorded in Settings → Change history and can be undone there.", Modifier.padding(top = 8.dp))
                }
            }
            if (results.isNotEmpty()) {
                item { SectionLabel("Results") }
                items(results) { r ->
                    Note("${r.title}: ${r.message}", Modifier.padding(vertical = 4.dp), color = if (r.outcome == Outcome.SUCCESS) BlindiColors.Success else BlindiColors.Warning)
                }
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }

    if (confirm && plan != null) {
        val chosen = plan.changes.filter { it.id in selected }
        ConfirmDialog(
            title = "Apply ${profile.title}?",
            sections = listOf(
                ConfirmSection("Reversible changes", chosen.filter { it.reversibility == Reversibility.REVERSIBLE }.joinToString("\n") { "• ${it.title}" }.ifEmpty { "None" }),
                ConfirmSection("Uncertain side effects", chosen.filter { it.reversibility == Reversibility.UNCERTAIN }.joinToString("\n") { "• ${it.title}: ${it.affects}" }.ifEmpty { "None" }),
                ConfirmSection("Irreversible changes", "None. BLIND-I does not make irreversible changes."),
                ConfirmSection("Not applied", "${plan.unsupported.size} unsupported and ${plan.manual.size} manual recommendations."),
            ),
            confirmLabel = "Apply",
            acknowledgement = if (chosen.any { it.reversibility == Reversibility.UNCERTAIN }) "I understand some features may stop working" else null,
            onConfirm = {
                confirm = false
                viewModel.apply(chosen)
            },
            onDismiss = { confirm = false },
        )
    }
}

private fun LazyListScope.section(title: String, entries: List<PlanItem>, row: @Composable (PlanItem) -> Unit) {
    item(key = "h_$title") { SectionLabel(title) }
    if (entries.isEmpty()) item(key = "e_$title") { Note("Nothing here for this profile.") }
    items(entries, key = { "${title.take(8)}_${it.id}" }) { entry -> Column { row(entry); BlindiDivider() } }
}

@Composable
private fun PlanText(item: PlanItem) {
    Column(Modifier.padding(vertical = 10.dp)) {
        Text(item.title, style = MaterialTheme.typography.titleSmall)
        Note(item.detail)
        Note("Effect: ${item.affects}")
        Note(item.reversibility.label, color = if (item.reversibility == Reversibility.UNCERTAIN) BlindiColors.Warning else BlindiColors.TextSecondary)
    }
}
