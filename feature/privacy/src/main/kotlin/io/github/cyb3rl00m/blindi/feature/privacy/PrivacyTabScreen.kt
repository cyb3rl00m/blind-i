package io.github.cyb3rl00m.blindi.feature.privacy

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
import io.github.cyb3rl00m.blindi.core.flows.ProfilePickerPanel
import io.github.cyb3rl00m.blindi.core.flows.SecureDnsPanel
import io.github.cyb3rl00m.blindi.core.flows.TrackingPanel
import io.github.cyb3rl00m.blindi.core.flows.VpnAppsPanel
import io.github.cyb3rl00m.blindi.core.ui.HubRow
import io.github.cyb3rl00m.blindi.core.ui.ScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SegmentContent
import io.github.cyb3rl00m.blindi.core.ui.SegmentedTabs

/** Privacy tab: protection controls directly on four segments, with advanced tools at the bottom of each. */
@Composable
fun PrivacyTabScreen(
    onOpenShizuku: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenTrackers: () -> Unit,
    onOpenPrivateDns: () -> Unit,
    onOpenBlocklists: () -> Unit,
    onOpenReport: () -> Unit,
) {
    var segment by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        ScreenHeader("Privacy", "Encrypted DNS, tracking protection, profiles and VPN.")
        SegmentedTabs(listOf("Secure DNS", "Tracking", "Profile", "VPN"), segment, { segment = it })
        SegmentContent(segment) { index ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(8.dp))
                when (index) {
                    0 -> {
                        SecureDnsPanel()
                        SectionLabel("Advanced")
                        HubRow("Blocklists and allowlist", "Import lists, allow domains, see what was blocked", onOpenBlocklists)
                        HubRow("Private DNS manually", "Hostnames and the menu path for your phone", onOpenPrivateDns)
                    }
                    1 -> {
                        TrackingPanel(onSetUpShizuku = onOpenShizuku)
                        SectionLabel("More")
                        HubRow("Tracker SDKs in apps", "Which apps contain advertising and analytics code", onOpenTrackers)
                        HubRow("Privacy report", "How your score is calculated; save it as Markdown", onOpenReport)
                    }
                    2 -> {
                        ProfilePickerPanel(onSetUpShizuku = onOpenShizuku)
                        SectionLabel("More")
                        HubRow("Review every change", "Full plan with uncertain and manual items", onOpenProfiles)
                    }
                    else -> VpnAppsPanel()
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
