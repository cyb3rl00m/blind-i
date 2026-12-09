package io.github.cyb3rl00m.blindi.core.flows

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.StatusPill
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors

/** Live protection status for the Home screen; each pill opens where it can be changed. */
@Composable
fun QuickStatusRow(onDns: () -> Unit, onShizuku: () -> Unit, onFDroid: () -> Unit) {
    val vm: FlowsViewModel = hiltViewModel()
    val dns by vm.dnsStatus.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val audit by vm.audit.collectAsStateWithLifecycle()
    OnResume { vm.refresh() }
    val privateDns = audit.audit?.findings?.firstOrNull { it.id == "private_dns" }?.value?.contains('.') == true
    val dnsOn = dns.running || privateDns
    val fdroid = vm.installer.isInstalled()
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.clickable(onClick = onDns)) {
            StatusPill(if (dnsOn) "Secure DNS on" else "Secure DNS off", if (dnsOn) BlindiColors.Success else BlindiColors.Warning)
        }
        if (dns.running && dns.blocking) StatusPill("${dns.blocked} blocked", BlindiColors.Success)
        Row(Modifier.clickable(onClick = onShizuku)) {
            StatusPill("Shizuku ${shizuku.label().lowercase()}", if (shizuku is ShizukuStatus.Ready) BlindiColors.Success else BlindiColors.Warning)
        }
        Row(Modifier.clickable(onClick = onFDroid)) {
            StatusPill(if (fdroid) "F-Droid ready" else "No F-Droid", if (fdroid) BlindiColors.Success else BlindiColors.Warning)
        }
    }
}
