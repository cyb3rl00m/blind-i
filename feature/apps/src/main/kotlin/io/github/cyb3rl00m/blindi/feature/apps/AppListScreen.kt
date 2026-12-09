package io.github.cyb3rl00m.blindi.feature.apps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.Tag
import io.github.cyb3rl00m.blindi.core.ui.color
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel

@Composable
fun AppListRoute(initialFilter: String?, onBack: (() -> Unit)?, onOpenApp: (String) -> Unit) {
    val viewModel: AppsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(AppFilter.entries.firstOrNull { it.name == initialFilter } ?: AppFilter.USER) }
    var query by rememberSaveable { mutableStateOf("") }
    val apps = state.inventory?.apps.orEmpty()
    val shown = filterApps(apps, filter, query)

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            if (onBack != null) SubScreenHeader("Apps", onBack, if (state.scanning) "Scanning…" else "${shown.size} of ${apps.size} packages")
            else Note(if (state.scanning) "Scanning…" else "${shown.size} of ${apps.size} packages", Modifier.padding(vertical = 12.dp))
        }
        item {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search name or package") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppFilter.entries.forEach { f ->
                        FilterChip(selected = f == filter, onClick = { filter = f }, label = { Text(f.label) })
                    }
                }
                state.error?.let { Note(it, color = BlindiColors.Critical) }
            }
        }
        items(shown, key = { it.packageName }) { app -> AppRow(app) { onOpenApp(app.packageName) } }
        item { Spacer(Modifier.padding(16.dp)) }
    }
}

@Composable
fun AppRow(app: InstalledApp, onClick: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.titleSmall)
                Text(app.packageName, style = MonoLabel, color = BlindiColors.TextSecondary)
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (app.isSystem) Tag(app.classification.risk.label, color = app.classification.risk.color())
                    if (!app.installedForUser) Tag("Removed for user") else if (!app.enabled) Tag("Disabled")
                    if (app.trackers.isNotEmpty()) Tag("${app.trackers.size} tracker${if (app.trackers.size == 1) "" else "s"}", color = BlindiColors.Warning)
                }
            }
            Spacer(Modifier.width(8.dp))
            Text("›", style = MaterialTheme.typography.titleMedium, color = BlindiColors.TextSecondary)
        }
        BlindiDivider()
    }
}
