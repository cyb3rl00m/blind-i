package io.github.cyb3rl00m.blindi.feature.apps

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.apps.PackageCatalog
import io.github.cyb3rl00m.blindi.core.ui.HubRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.ScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel

data class AppsHubEntry(val title: String, val subtitle: String, val onClick: () -> Unit)

@Composable
fun AppsHubScreen(onOpenList: () -> Unit, entries: List<AppsHubEntry>) {
    val viewModel: AppsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val inventory = state.inventory

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item { ScreenHeader("Apps", "Reduce Google dependence, remove bloat and switch to open-source apps.") }
        item {
            Note(
                inventory?.let {
                    "Detected: ${it.vendor.displayName}. BLIND-I knows ${PackageCatalog.coverage(it.vendor)} packages for this device."
                } ?: if (state.scanning) "Scanning…" else "No app scan yet.",
            )
        }
        item { SectionLabel("Tools") }
        item {
            HubRow(
                "Installed apps",
                inventory?.let { inv -> "${inv.apps.count { !it.isSystem }} yours · ${inv.apps.count { it.isSystem }} preinstalled" }
                    ?: "Permissions, trackers and risk of every package",
                onOpenList,
            )
        }
        items(entries, key = { it.title }) { HubRow(it.title, it.subtitle, it.onClick) }
    }
}
