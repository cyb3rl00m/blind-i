package io.github.cyb3rl00m.blindi.feature.apps

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.apps.SensitivePermissions
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.Verification
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.InfoRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.Tag
import io.github.cyb3rl00m.blindi.core.ui.color
import io.github.cyb3rl00m.blindi.core.ui.openAppDetails
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.tryStart

/**
 * Details of one package, with privileged actions (Shizuku) and an optional slot
 * for content from other features, such as open-source alternatives.
 */
@Composable
fun AppDetailRoute(
    packageName: String,
    onBack: () -> Unit,
    onOpenShizuku: () -> Unit,
    extraActions: @Composable (InstalledApp) -> Unit = {},
) {
    val viewModel: AppsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val app = state.inventory?.apps?.firstOrNull { it.packageName == packageName }
    val context = LocalContext.current

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        if (app == null) {
            item {
                Column {
                    SubScreenHeader(packageName, onBack)
                    Note(if (state.scanning) "Scanning…" else "This package is not in the latest scan.")
                }
            }
            return@LazyColumn
        }
        item {
            Column {
                SubScreenHeader(app.label, onBack, app.packageName)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(app.classification.risk.label, color = app.classification.risk.color())
                    if (app.isGoogle) Tag("Google")
                    if (!app.installedForUser) Tag("Removed for user") else if (!app.enabled) Tag("Disabled")
                }
            }
        }
        item {
            Column {
                SectionLabel("What it is")
                app.classification.name?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                Note(app.classification.purpose)
                Spacer(Modifier.height(8.dp))
                Text("If disabled or removed", style = MaterialTheme.typography.titleSmall)
                Note(app.classification.consequence)
                if (!app.classification.fromCatalog && app.isSystem) {
                    Note("BLIND-I has no verified information about this package for your manufacturer.", Modifier.padding(top = 8.dp))
                }
            }
        }
        item {
            Column {
                SectionLabel("Package")
                InfoRow("Version", app.versionName ?: "Not reported")
                InfoRow("Type", if (app.isSystem) "Preinstalled (system)" else "Installed by you")
                InfoRow("Installed from", app.installer ?: "Unknown or preinstalled", mono = app.installer != null)
                InfoRow("Internet access", if (app.requestsInternet) "Requested" else "Not requested")
            }
        }

        item { SectionLabel("Sensitive permissions") }
        if (app.sensitivePermissions.isEmpty()) item { Note("None requested.") }
        items(app.sensitivePermissions.groupBy { it.group }.entries.toList(), key = { it.key.name }) { (group, grants) ->
            val granted = grants.any { it.granted }
            Column {
                InfoRow(
                    "${group.label} · ${if (granted) "granted" else "requested, not granted"}",
                    group.explanation + "\n" + grants.joinToString("\n") { it.permission.removePrefix("android.permission.") },
                )
                BlindiDivider()
            }
        }
        val reasons = SensitivePermissions.excessiveReasons(app)
        if (reasons.isNotEmpty()) {
            item { Note("Broad access (inferred): ${reasons.joinToString()}.", Modifier.padding(top = 8.dp), color = BlindiColors.Warning) }
        }

        item {
            Column {
                SectionLabel("Tracker SDKs")
                when {
                    app.trackers.isEmpty() && app.trackerScan == Verification.UNKNOWN -> Note("The system did not allow BLIND-I to read this app's components.")
                    app.trackers.isEmpty() -> Note("No known tracker SDK found in the manifest. Trackers that register no components cannot be seen this way.")
                    else -> Note("Containing an SDK does not make an app malicious. The evidence is listed so you can judge.")
                }
            }
        }
        items(app.trackers, key = { it.name }) { tracker ->
            Column {
                InfoRow("${tracker.name} · ${tracker.category.label}", tracker.evidence.joinToString("\n"), mono = true)
                BlindiDivider()
            }
        }

        item {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Actions")
                OutlinedButton(onClick = { context.openAppDetails(app.packageName) }) { Text("Open in Android settings") }
                if (!app.isSystem && app.installedForUser) {
                    OutlinedButton(onClick = {
                        context.tryStart(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")))
                    }) { Text("Uninstall") }
                }
                PackageActionsSection(app, onOpenShizuku)
                extraActions(app)
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
