package io.github.cyb3rl00m.blindi.feature.privacy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import io.github.cyb3rl00m.blindi.core.apps.Outcome
import io.github.cyb3rl00m.blindi.core.apps.PackageOperations
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.openAppDetails
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.apps.InventoryState
import io.github.cyb3rl00m.blindi.core.apps.SensitivePermissions
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.PermissionGroup
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.HubRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.ScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PrivacyViewModel @Inject constructor(
    private val repository: AppInventoryRepository,
    private val operations: PackageOperations,
    gateway: PrivilegedGateway,
) : ViewModel() {
    val state: StateFlow<InventoryState> = repository.state
    val shizuku: StateFlow<ShizukuStatus> = gateway.status

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Revokes every granted permission of [group] from [app]. Each change is recorded in the history. */
    fun revoke(app: InstalledApp, group: PermissionGroup) {
        viewModelScope.launch {
            val grants = app.sensitivePermissions.filter { it.group == group && it.granted }
            val results = grants.map { operations.revoke(app.packageName, it.permission) }
            _message.value = "${app.label}: ${results.count { it.outcome == Outcome.SUCCESS }} of ${grants.size} " +
                "${group.label.lowercase()} permissions revoked." + results.filter { it.outcome != Outcome.SUCCESS }.joinToString("") { " ${it.message}" }
        }
    }

    init {
        val current = repository.state.value
        if (current.inventory == null && !current.scanning) viewModelScope.launch { repository.refresh() }
    }
}

/** Apps that currently hold [group], user-installed first. */
fun appsHolding(apps: List<InstalledApp>, group: PermissionGroup): List<InstalledApp> =
    apps.filter { it.installedForUser && group in it.grantedGroups }.sortedWith(compareBy({ it.isSystem }, { it.label.lowercase() }))

@Composable
fun PermissionAuditRoute(onBack: (() -> Unit)?, onOpenApp: (String) -> Unit) {
    val viewModel: PrivacyViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var revokeTarget by remember { mutableStateOf<Pair<InstalledApp, PermissionGroup>?>(null) }
    val apps = state.inventory?.apps.orEmpty()
    var expanded by remember { mutableStateOf<PermissionGroup?>(null) }
    val context = LocalContext.current
    val flagged = apps.mapNotNull { app -> SensitivePermissions.excessiveReasons(app).takeIf { it.isNotEmpty() }?.let { app to it } }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            val intro = "Which apps can use your location, camera, microphone, messages and more. Tap a permission to see the apps; " +
                if (shizuku is ShizukuStatus.Ready) "revoke it right here." else "revoke it in Android settings, or here with Shizuku."
            if (onBack != null) SubScreenHeader("Permission audit", onBack, intro) else ScreenHeader("Permissions", intro)
        }
        message?.let { item { Note(it, color = BlindiColors.Warning) } }
        item { SectionLabel("Broad access · inferred") }
        if (flagged.isEmpty()) item { Note(if (state.scanning) "Scanning…" else "No app you installed matched BLIND-I's rules.") }
        items(flagged, key = { "flag_" + it.first.packageName }) { (app, reasons) ->
            AppLine(app.label, reasons.joinToString(), onClick = { onOpenApp(app.packageName) })
        }
        item { SectionLabel("By permission") }
        items(PermissionGroup.entries, key = { it.name }) { group ->
            val holders = appsHolding(apps, group)
            Column {
                Row(
                    Modifier.fillMaxWidth().clickable { expanded = if (expanded == group) null else group }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(group.label, style = MaterialTheme.typography.titleSmall)
                        Note(group.explanation)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${holders.size}", style = MonoLabel, color = BlindiColors.TextSecondary)
                }
                AnimatedVisibility(expanded == group) {
                    Column {
                        holders.forEach { app ->
                            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                AppLine(app.label, if (app.isSystem) "Preinstalled" else "Installed by you", Modifier.weight(1f)) {
                                    onOpenApp(app.packageName)
                                }
                                if (shizuku is ShizukuStatus.Ready) {
                                    TextButton(onClick = { revokeTarget = app to group }) { Text("Revoke") }
                                } else {
                                    TextButton(onClick = { context.openAppDetails(app.packageName) }) { Text("Manage") }
                                }
                            }
                        }
                    }
                }
                BlindiDivider()
            }
        }
        item { Note("On Xiaomi, Redmi and POCO phones, HyperOS/MIUI adds its own permission layer. BLIND-I sees Android's standard grants only.", Modifier.padding(vertical = 24.dp)) }
    }

    revokeTarget?.let { (app, group) ->
        ConfirmDialog(
            title = "Revoke ${group.label.lowercase()} from ${app.label}?",
            sections = listOf(
                ConfirmSection("Effect", "${app.label} loses this access now. It may ask again, or some features may stop."),
                ConfirmSection("How to undo", "Grant it again in Android Settings → Apps → ${app.label} → Permissions."),
            ),
            confirmLabel = "Revoke",
            onConfirm = {
                revokeTarget = null
                viewModel.revoke(app, group)
            },
            onDismiss = { revokeTarget = null },
        )
    }
}

@Composable
fun TrackersRoute(onBack: () -> Unit, onOpenApp: (String) -> Unit) {
    val viewModel: PrivacyViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tracked = state.inventory?.apps.orEmpty()
        .filter { it.trackers.isNotEmpty() && it.installedForUser }
        .sortedWith(compareBy({ it.isSystem }, { -it.trackers.size }, { it.label.lowercase() }))
    val bySdk = tracked.flatMap { app -> app.trackers.map { it.name to app } }.groupBy({ it.first }, { it.second })

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            SubScreenHeader(
                "Trackers", onBack,
                "Known advertising, analytics and crash-reporting SDKs found in app manifests. " +
                    "An SDK in an app does not make the app malicious.",
            )
        }
        item { SectionLabel("Apps · ${tracked.size}") }
        if (tracked.isEmpty()) item { Note(if (state.scanning) "Scanning…" else "No known tracker SDK found.") }
        items(tracked, key = { it.packageName }) { app ->
            AppLine(app.label, app.trackers.joinToString { "${it.name} (${it.category.label})" }) { onOpenApp(app.packageName) }
        }
        item { SectionLabel("SDKs · ${bySdk.size}") }
        items(bySdk.entries.sortedByDescending { it.value.size }, key = { "sdk_" + it.key }) { (sdk, apps) ->
            Column {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(sdk, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text("${apps.size} app${if (apps.size == 1) "" else "s"}", style = MonoLabel, color = BlindiColors.TextSecondary)
                }
                BlindiDivider()
            }
        }
        item {
            Note(
                "Detection reads activities, services, receivers, providers and meta-data. SDKs that register none of these " +
                    "are not detected. To block tracker traffic, use DNS filtering or a filtering Private DNS provider.",
                Modifier.padding(vertical = 24.dp),
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AppLine(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Note(subtitle)
            }
            Text("›", style = MaterialTheme.typography.titleMedium, color = BlindiColors.TextSecondary)
        }
        BlindiDivider()
    }
}
