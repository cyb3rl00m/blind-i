package io.github.cyb3rl00m.blindi.feature.privacy

import androidx.compose.foundation.clickable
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
) : ViewModel() {
    val state: StateFlow<InventoryState> = repository.state

    init {
        val current = repository.state.value
        if (current.inventory == null && !current.scanning) viewModelScope.launch { repository.refresh() }
    }
}

/** Apps that currently hold [group], user-installed first. */
fun appsHolding(apps: List<InstalledApp>, group: PermissionGroup): List<InstalledApp> =
    apps.filter { it.installedForUser && group in it.grantedGroups }.sortedWith(compareBy({ it.isSystem }, { it.label.lowercase() }))

data class PrivacyHubEntry(val title: String, val subtitle: String, val onClick: () -> Unit)

@Composable
fun PrivacyHubScreen(entries: List<PrivacyHubEntry>) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item { ScreenHeader("Privacy", "Permissions, trackers, encrypted DNS and privacy profiles.") }
        item { SectionLabel("Tools") }
        items(entries, key = { it.title }) { HubRow(it.title, it.subtitle, it.onClick) }
    }
}

@Composable
fun PermissionAuditRoute(onBack: () -> Unit, onOpenApp: (String) -> Unit) {
    val viewModel: PrivacyViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val apps = state.inventory?.apps.orEmpty()
    var expanded by remember { mutableStateOf<PermissionGroup?>(null) }
    val flagged = apps.mapNotNull { app -> SensitivePermissions.excessiveReasons(app).takeIf { it.isNotEmpty() }?.let { app to it } }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            SubScreenHeader(
                "Permission audit", onBack,
                "Which apps currently hold sensitive permissions. Change them in Android settings or, with Shizuku, from the app page.",
            )
        }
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
                if (expanded == group) {
                    holders.forEach { app ->
                        AppLine(app.label, if (app.isSystem) "Preinstalled" else "Installed by you", Modifier.padding(start = 12.dp)) {
                            onOpenApp(app.packageName)
                        }
                    }
                }
                BlindiDivider()
            }
        }
        item { Note("On Xiaomi, Redmi and POCO phones, HyperOS/MIUI adds its own permission layer. BLIND-I sees Android's standard grants only.", Modifier.padding(vertical = 24.dp)) }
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
