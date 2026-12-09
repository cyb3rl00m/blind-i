package io.github.cyb3rl00m.blindi.feature.apps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.flows.FDroidPanel
import io.github.cyb3rl00m.blindi.core.flows.FlowsViewModel
import io.github.cyb3rl00m.blindi.core.flows.ReplaceAppsPanel
import io.github.cyb3rl00m.blindi.core.flows.label
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.HubRow
import io.github.cyb3rl00m.blindi.core.ui.ScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.SegmentContent
import io.github.cyb3rl00m.blindi.core.ui.SegmentedTabs
import io.github.cyb3rl00m.blindi.core.flows.AppLockPanel

/**
 * Apps tab: one screen with three segments instead of a hub of sub-screens.
 * Replace = open-source swaps, Remove = De-Google center, All apps = full inventory.
 */
@Composable
fun AppsTabScreen(
    onOpenApp: (String) -> Unit,
    onOpenShizuku: () -> Unit,
    onOpenCatalogue: () -> Unit,
    onOpenMinimalist: () -> Unit,
) {
    val flows: FlowsViewModel = hiltViewModel()
    val shizuku by flows.shizuku.collectAsStateWithLifecycle()
    var segment by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            ScreenHeader("Apps", "Replace, remove and review every app on this phone.")
            if (shizuku !is ShizukuStatus.Ready) {
                HubRow("Shizuku · ${shizuku.label()}", "Needed to remove preinstalled apps and services", onOpenShizuku)
            }
            SegmentedTabs(listOf("Replace", "Remove", "Lock", "All apps"), segment, { segment = it })
        }
        SegmentContent(segment) { index ->
            when (index) {
                0 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(8.dp))
                    if (!flows.installer.isInstalled()) FDroidPanel()
                    ReplaceAppsPanel(onSetUpShizuku = onOpenShizuku)
                    HubRow("Browse all open-source apps", "Catalogue with licences, sources and comparisons", onOpenCatalogue)
                    HubRow("Minimal home screen", "Text-only launcher, greyscale and fewer interruptions", onOpenMinimalist)
                    Spacer(Modifier.height(24.dp))
                }
                1 -> DeGoogleRoute(onBack = null, onOpenApp = onOpenApp, onOpenShizuku = onOpenShizuku)
                2 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(8.dp))
                    AppLockPanel(onSetUpShizuku = onOpenShizuku)
                    Spacer(Modifier.height(24.dp))
                }
                else -> AppListRoute(initialFilter = null, onBack = null, onOpenApp = onOpenApp)
            }
        }
    }
}
