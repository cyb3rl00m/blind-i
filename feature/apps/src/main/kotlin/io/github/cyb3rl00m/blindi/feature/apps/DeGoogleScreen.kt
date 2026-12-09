package io.github.cyb3rl00m.blindi.feature.apps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.HubRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel

/** Packages grouped for the De-Google center. Only active packages are shown. */
data class DeGoogleGroups(
    val googleSafe: List<InstalledApp>,
    val googleReview: List<InstalledApp>,
    val googleKeep: List<InstalledApp>,
    val vendorSafe: List<InstalledApp>,
    val vendorReview: List<InstalledApp>,
    val changed: List<InstalledApp>,
)

fun groupForDeGoogle(apps: List<InstalledApp>): DeGoogleGroups {
    val active = apps.filter { it.isSystem && it.enabled && it.installedForUser }
    fun List<InstalledApp>.risk(r: RiskClass) = filter { it.classification.risk == r }
    val google = active.filter { it.isGoogle }
    val vendor = active.filter { !it.isGoogle && it.classification.fromCatalog }
    return DeGoogleGroups(
        googleSafe = google.risk(RiskClass.SAFE_CANDIDATE),
        googleReview = google.risk(RiskClass.REVIEW),
        googleKeep = google.risk(RiskClass.CRITICAL),
        vendorSafe = vendor.risk(RiskClass.SAFE_CANDIDATE),
        vendorReview = vendor.risk(RiskClass.REVIEW),
        changed = apps.filter { it.isSystem && (!it.enabled || !it.installedForUser) },
    )
}

@Composable
fun DeGoogleRoute(onBack: (() -> Unit)?, onOpenApp: (String) -> Unit, onOpenShizuku: () -> Unit) {
    val viewModel: AppsViewModel = hiltViewModel()
    val actions: PackageActionsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shizuku by actions.shizuku.collectAsStateWithLifecycle()
    val inventory = state.inventory
    val groups = groupForDeGoogle(inventory?.apps.orEmpty())
    val playServices = inventory?.apps?.firstOrNull { it.packageName == "com.google.android.gms" }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        if (onBack != null) {
            item {
                SubScreenHeader(
                    "De-Google center", onBack,
                    "Reduce Google and manufacturer apps on this device. Nothing changes until you confirm each step.",
                )
            }
        }
        item {
            Column {
                SectionLabel("Your device")
                Note(inventory?.vendor?.displayName?.let { "Manufacturer profile: $it" } ?: if (state.scanning) "Scanning…" else "No scan yet.")
                Note(
                    "Google Play Services: " + when {
                        playServices == null -> "not present"
                        playServices.enabled && playServices.installedForUser -> "active. BLIND-I never removes it; many apps need it."
                        else -> "not active"
                    },
                )
                if (shizuku !is ShizukuStatus.Ready) {
                    HubRow("Shizuku needed for changes", shizuku.describe(), onOpenShizuku)
                }
                Note(
                    "Disabling apps reduces Google's footprint but does not remove Google from the system. " +
                        "Only a de-Googled operating system does that.",
                    Modifier.padding(top = 8.dp),
                )
            }
        }
        section("Google apps · safe candidates", groups.googleSafe, onOpenApp, "None active.")
        section("Google apps · review first", groups.googleReview, onOpenApp, "None active.")
        section("Manufacturer and partner apps · safe candidates", groups.vendorSafe, onOpenApp, "None active.")
        section("Manufacturer and partner apps · review first", groups.vendorReview, onOpenApp, "None active.")
        section("Changed by you (disabled or removed)", groups.changed, onOpenApp, "Nothing disabled yet.")
        item {
            Column {
                SectionLabel("Keep · ${groups.googleKeep.size} critical Google components")
                Note(groups.googleKeep.joinToString { it.label }.ifEmpty { "None found." })
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    apps: List<InstalledApp>,
    onOpenApp: (String) -> Unit,
    empty: String,
) {
    item(key = "h_$title") { SectionLabel("$title · ${apps.size}") }
    if (apps.isEmpty()) item(key = "e_$title") { Note(empty) }
    items(apps, key = { "$title ${it.packageName}" }) { app -> DeGoogleRow(app) { onOpenApp(app.packageName) } }
}

@Composable
private fun DeGoogleRow(app: InstalledApp, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Row {
            Text(app.classification.name ?: app.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("›", color = BlindiColors.TextSecondary)
        }
        Text(app.packageName, style = MonoLabel, color = BlindiColors.TextSecondary)
        Note(app.classification.consequence)
    }
}
