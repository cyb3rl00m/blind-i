package io.github.cyb3rl00m.blindi.feature.apps

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.apps.AlternativeCatalog
import io.github.cyb3rl00m.blindi.core.apps.DistributionSource
import io.github.cyb3rl00m.blindi.core.apps.OpenSourceApp
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.InfoRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.Tag
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel
import io.github.cyb3rl00m.blindi.core.ui.tryStart

/**
 * Hands installation to F-Droid (or a compatible client), which verifies the signed repository
 * index and asks Android for install confirmation. BLIND-I never downloads APKs itself.
 * Returns a sentence describing what was opened.
 */
fun Context.openInstallSource(app: OpenSourceApp): String {
    val uri = Uri.parse(app.storePage)
    if (app.source == DistributionSource.FDROID) {
        for (client in AlternativeCatalog.fdroidClients) {
            if (tryStart(Intent(Intent.ACTION_VIEW, uri).setPackage(client))) return "Opened in your F-Droid app."
        }
        tryStart(Intent(Intent.ACTION_VIEW, uri))
        return "No F-Droid app found, so the F-Droid page opened in your browser. Install F-Droid first for verified installs."
    }
    tryStart(Intent(Intent.ACTION_VIEW, uri))
    return "Opened the developer's official page."
}

@Composable
fun AlternativesRoute(onBack: () -> Unit, onOpenAlternative: (String, String?) -> Unit) {
    val viewModel: AppsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installed = state.inventory?.apps.orEmpty()
    val suggestions = AlternativeCatalog.suggestions(installed)
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim().lowercase()
    val catalog = AlternativeCatalog.apps.filter {
        q.isEmpty() || it.name.lowercase().contains(q) || it.category.lowercase().contains(q) || it.description.lowercase().contains(q)
    }.groupBy { it.category }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            SubScreenHeader(
                "Open-source alternatives", onBack,
                "Replacements for proprietary apps. Suggestions, not endorsements: BLIND-I installs nothing and removes nothing by itself.",
            )
        }
        item { SectionLabel("Suggested for this phone · ${suggestions.size}") }
        if (suggestions.isEmpty()) item { Note(if (state.scanning) "Scanning…" else "No mapped proprietary app is active.") }
        items(suggestions, key = { "s_" + it.installed.packageName }) { s ->
            Column {
                Text("${s.installed.label} detected", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                s.alternatives.forEach { alt ->
                    val have = installed.any { it.packageName == alt.packageName && it.installedForUser }
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenAlternative(alt.packageName, s.installed.packageName) }.padding(vertical = 8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Suggested alternative: ${alt.name}")
                            Note(if (have) "Already installed" else alt.description)
                        }
                        Text("›", color = BlindiColors.TextSecondary)
                    }
                }
                BlindiDivider()
            }
        }
        item {
            Column {
                SectionLabel("Catalogue")
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Search apps or categories") }, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        catalog.forEach { (category, apps) ->
            item(key = "c_$category") { SectionLabel(category) }
            items(apps, key = { "a_" + it.packageName }) { app ->
                Column {
                    Row(Modifier.fillMaxWidth().clickable { onOpenAlternative(app.packageName, null) }.padding(vertical = 10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(app.name, style = MaterialTheme.typography.titleSmall)
                            Note(app.description)
                        }
                        Spacer(Modifier.width(8.dp))
                        Tag(if (app.openSource) app.license else "Source-available")
                    }
                    BlindiDivider()
                }
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
fun AlternativeDetailRoute(packageName: String, comparedWith: String?, onBack: () -> Unit) {
    val viewModel: AppsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val app = AlternativeCatalog.app(packageName)
    val current: InstalledApp? = comparedWith?.let { pkg -> state.inventory?.apps?.firstOrNull { it.packageName == pkg } }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        if (app == null) {
            item { SubScreenHeader(packageName, onBack, "Not in BLIND-I's catalogue.") }
            return@LazyColumn
        }
        item {
            Column {
                SubScreenHeader(app.name, onBack, app.description)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(if (app.openSource) "Open source" else "Source-available", color = if (app.openSource) BlindiColors.Success else BlindiColors.Warning)
                    Tag(app.category)
                }
            }
        }
        item {
            Column {
                SectionLabel("Details")
                InfoRow("Developer", app.developer)
                InfoRow("Licence", app.license)
                InfoRow("Source code", app.repository, mono = true)
                InfoRow("Get it from", app.source.label)
                InfoRow("Package", app.packageName, mono = true)
                InfoRow("Privacy", app.privacyNote)
                InfoRow("Version, Android versions and permissions", "Shown by ${if (app.source == DistributionSource.FDROID) "F-Droid" else "the developer"} before you install, from current signed data.")
            }
        }
        if (current != null) {
            item {
                Column {
                    SectionLabel("Compared with ${current.label}")
                    CompareRow("Licence", "Proprietary", app.license)
                    CompareRow("Trackers found", current.trackers.joinToString { it.name }.ifEmpty { "None detected" }, "Listed as anti-features on F-Droid if present")
                    CompareRow(
                        "Sensitive permissions granted",
                        current.grantedGroups.joinToString { it.label }.ifEmpty { "None" },
                        "You grant them after installing",
                    )
                    CompareRow("Installed from", current.installer ?: "Preinstalled", app.source.label)
                    CompareRow("Features", current.classification.purpose, app.description)
                    CompareRow("Storage", "See Android app info", "Shown by the store before install")
                    Note("BLIND-I does not uninstall ${current.label}. After trying ${app.name}, you can disable the original in the De-Google center.", Modifier.padding(top = 8.dp))
                }
            }
        }
        item {
            Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { opened = context.openInstallSource(app) }) {
                    Text(if (app.source == DistributionSource.FDROID) "Install with F-Droid" else "Open official site")
                }
                TextButton(onClick = { context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(app.repository))) }) { Text("View source code") }
                opened?.let { Note(it) }
                Note("Installation always happens in the store app and Android asks you to confirm. BLIND-I never downloads APK files.")
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CompareRow(label: String, current: String, alternative: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, style = MonoLabel, color = BlindiColors.TextSecondary)
        Row {
            Text(current, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 8.dp))
            Text(alternative, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        }
    }
    BlindiDivider()
}
