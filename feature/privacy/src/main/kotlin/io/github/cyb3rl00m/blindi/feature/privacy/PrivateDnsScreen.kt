package io.github.cyb3rl00m.blindi.feature.privacy

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.apps.Vendors
import io.github.cyb3rl00m.blindi.core.database.OperationHistoryRepository
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import io.github.cyb3rl00m.blindi.core.model.Vendor
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedCommands
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedCommands.PrivateDnsMode
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel
import io.github.cyb3rl00m.blindi.core.ui.tryStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class DnsProvider(
    val name: String,
    val hostname: String,
    val filtering: String,
    val operator: String,
)

object DnsProviders {
    val all = listOf(
        DnsProvider("AdGuard DNS", "dns.adguard-dns.com", "Blocks ads and trackers.", "AdGuard Software Ltd, Cyprus."),
        DnsProvider("AdGuard DNS (unfiltered)", "unfiltered.adguard-dns.com", "No filtering.", "AdGuard Software Ltd, Cyprus."),
        DnsProvider("Mullvad DNS", "dns.mullvad.net", "No filtering.", "Mullvad VPN AB, Sweden."),
        DnsProvider("Mullvad DNS (ad blocking)", "adblock.dns.mullvad.net", "Blocks ads and trackers.", "Mullvad VPN AB, Sweden."),
        DnsProvider("Mullvad DNS (base)", "base.dns.mullvad.net", "Blocks ads, trackers and malware.", "Mullvad VPN AB, Sweden."),
        DnsProvider("Quad9", "dns.quad9.net", "Blocks known malicious domains.", "Quad9 Foundation, Switzerland (non-profit)."),
        DnsProvider(
            "NextDNS", "dns.nextdns.io",
            "Filtering you configure in a NextDNS profile. Add your profile ID below for your own filters.",
            "NextDNS Inc., USA. The free plan has a monthly query limit.",
        ),
    )

    /** NextDNS profile IDs are short hexadecimal strings. */
    fun nextDnsHost(profileId: String): String? =
        profileId.trim().lowercase().takeIf { it.matches(Regex("^[a-f0-9]{6,12}$")) }?.let { "$it.dns.nextdns.io" }
}

@HiltViewModel
class PrivateDnsViewModel @Inject constructor(
    private val device: DeviceAuditRepository,
    apps: AppInventoryRepository,
    private val gateway: PrivilegedGateway,
    private val history: OperationHistoryRepository,
    private val clock: Clock,
) : ViewModel() {
    val audit = device.state
    val inventory = apps.state
    val shizuku: StateFlow<ShizukuStatus> = gateway.status

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        gateway.refreshStatus()
        if (device.state.value.audit == null) viewModelScope.launch { device.refresh() }
    }

    fun apply(mode: PrivateDnsMode, hostname: String?) {
        viewModelScope.launch {
            val result = gateway.setPrivateDns(mode, hostname)
            device.refresh()
            val now = device.state.value.audit?.findings?.firstOrNull { it.id == "private_dns" }?.value.orEmpty()
            val outcome = when {
                !result.success -> "FAILED"
                mode == PrivateDnsMode.HOSTNAME && hostname != null && now.contains(hostname) -> "SUCCESS"
                mode != PrivateDnsMode.HOSTNAME -> "SUCCESS"
                else -> "UNVERIFIED"
            }
            history.record(
                clock.millis(), "android.settings", "PRIVATE_DNS",
                outcome, "Mode ${mode.value}${hostname?.let { " · $it" } ?: ""}\n${result.output.take(300)}\n" +
                    "To undo: choose another option in BLIND-I → Privacy → Private DNS, or in Android network settings.",
            )
            _message.value = when (outcome) {
                "SUCCESS" -> "Private DNS updated. Now: $now"
                "UNVERIFIED" -> "Setting written. Android has not validated it on this network yet (now: $now)."
                else -> "Could not change Private DNS: ${result.output}"
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { device.refresh() }
    }
}

private fun Context.copy(text: String) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Private DNS hostname", text))
}

@Composable
fun PrivateDnsRoute(onBack: () -> Unit) {
    val viewModel: PrivateDnsViewModel = hiltViewModel()
    val audit by viewModel.audit.collectAsStateWithLifecycle()
    val inventory by viewModel.inventory.collectAsStateWithLifecycle()
    val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val current = audit.audit?.findings?.firstOrNull { it.id == "private_dns" }
    val vendor = inventory.inventory?.vendor ?: Vendor.OTHER
    var nextDnsId by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Pair<PrivateDnsMode, String?>?>(null) }
    val ready = shizuku is ShizukuStatus.Ready

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            SubScreenHeader(
                "Private DNS", onBack,
                "Encrypts the domain names your phone looks up, so your network operator cannot read them. " +
                    "The DNS provider you choose sees them instead.",
            )
        }
        item {
            Column {
                SectionLabel("Now")
                Text(current?.value ?: if (audit.scanning) "Checking…" else "Unknown", style = MaterialTheme.typography.titleSmall)
                current?.let { Note(it.explanation) }
                message?.let { Note(it, Modifier.padding(top = 8.dp), color = BlindiColors.Warning) }
                TextButton(onClick = viewModel::refresh) { Text("Check again") }
            }
        }
        item {
            Column {
                SectionLabel("How to set it")
                Note("On your phone: ${Vendors.privateDnsPath(vendor)}. Choose \"Private DNS provider hostname\" and paste a hostname from below.")
                OutlinedButton(onClick = { context.tryStart(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }, Modifier.padding(top = 8.dp)) {
                    Text("Open network settings")
                }
                Note(
                    if (ready) "Shizuku is connected: BLIND-I can also apply a provider for you after you confirm."
                    else "With Shizuku, BLIND-I can apply a provider for you. Without it, set it in Android settings.",
                    Modifier.padding(top = 8.dp),
                )
            }
        }
        item { SectionLabel("Providers") }
        items(DnsProviders.all, key = { it.hostname }) { provider ->
            Column {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(provider.name, style = MaterialTheme.typography.titleSmall)
                    Text(provider.hostname, style = MonoLabel, color = BlindiColors.TextSecondary)
                    Note("${provider.filtering} ${provider.operator}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { context.copy(provider.hostname) }) { Text("Copy hostname") }
                        if (ready) TextButton(onClick = { pending = PrivateDnsMode.HOSTNAME to provider.hostname }) { Text("Apply") }
                    }
                }
                BlindiDivider()
            }
        }
        item {
            Column(Modifier.padding(vertical = 12.dp)) {
                OutlinedTextField(
                    value = nextDnsId,
                    onValueChange = { nextDnsId = it },
                    label = { Text("NextDNS profile ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val host = DnsProviders.nextDnsHost(nextDnsId)
                if (host != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { context.copy(host) }) { Text("Copy $host") }
                        if (ready) TextButton(onClick = { pending = PrivateDnsMode.HOSTNAME to host }) { Text("Apply") }
                    }
                }
            }
        }
        if (ready) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { pending = PrivateDnsMode.AUTOMATIC to null }) { Text("Set to Automatic") }
                    TextButton(onClick = { pending = PrivateDnsMode.OFF to null }) { Text("Turn off") }
                }
            }
        }
        item {
            Column {
                Note(
                    "Some public Wi-Fi networks block encrypted DNS; if pages stop loading, switch to Automatic. " +
                        "Private DNS in hostname mode bypasses BLIND-I's DNS filtering, so use one or the other.",
                    Modifier.padding(vertical = 24.dp),
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    pending?.let { (mode, host) ->
        ConfirmDialog(
            title = "Change Private DNS?",
            sections = listOf(
                ConfirmSection("New setting", if (mode == PrivateDnsMode.HOSTNAME) "Provider hostname: $host" else mode.name.lowercase()),
                ConfirmSection("Effect", "All apps resolve domain names through this setting. If the provider is unreachable, websites may not load."),
                ConfirmSection("How to undo", "Choose another option here or in ${Vendors.privateDnsPath(vendor)}."),
            ),
            confirmLabel = "Apply",
            onConfirm = {
                pending = null
                viewModel.apply(mode, host?.takeIf { PrivilegedCommands.isValidHostname(it) })
            },
            onDismiss = { pending = null },
        )
    }
}
