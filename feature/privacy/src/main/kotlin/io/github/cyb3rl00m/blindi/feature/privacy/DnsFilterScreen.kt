package io.github.cyb3rl00m.blindi.feature.privacy

import android.app.Activity
import io.github.cyb3rl00m.blindi.core.flows.OnResume
import android.content.Context
import android.net.Uri
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import io.github.cyb3rl00m.blindi.core.dnsfilter.BlocklistStore
import io.github.cyb3rl00m.blindi.core.dnsfilter.DnsFilterMonitor
import io.github.cyb3rl00m.blindi.core.dnsfilter.HostsParser
import io.github.cyb3rl00m.blindi.core.dnsfilter.DnsPreset
import io.github.cyb3rl00m.blindi.core.dnsfilter.DnsPresets
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.InfoRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.openAppDetails
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class DnsFilterViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val store: BlocklistStore,
    device: DeviceAuditRepository,
) : ViewModel() {
    val info = store.info
    val status = DnsFilterMonitor.status
    val audit = device.state

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun start() = DnsFilterMonitor.start(context)
    fun stop() = DnsFilterMonitor.stop(context)

    /** Lists are loaded when filtering starts, so restart it to apply changes. */
    private fun applyIfRunning() {
        if (status.value.running) {
            stop()
            start()
        }
    }

    fun setPreset(preset: DnsPreset) {
        store.setPreset(preset)
        applyIfRunning()
    }

    fun setBlocking(block: Boolean) {
        store.setBlockTrackers(block)
        applyIfRunning()
    }

    fun allow(domain: String): Boolean = store.allow(domain).also { if (it) applyIfRunning() }

    fun removeAllowed(domain: String) {
        store.removeAllowed(domain)
        applyIfRunning()
    }

    fun clearImported() {
        store.clearImported()
        applyIfRunning()
    }

    fun importFile(uri: Uri) = work("Imported") {
        val domains = context.contentResolver.openInputStream(uri)?.bufferedReader()?.useLines { HostsParser.parse(it) }
            ?: error("Could not open the file.")
        store.saveImported(domains, "File: ${uri.lastPathSegment ?: "selected file"}")
    }

    fun download(url: String) = work("Downloaded") {
        store.saveImported(store.download(url), url)
    }

    private fun work(verb: String, block: suspend () -> Int) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _message.value = try {
                val count = withContext(Dispatchers.IO) { block() }
                applyIfRunning()
                "$verb $count valid domains."
            } catch (e: Exception) {
                "Failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                _busy.value = false
            }
        }
    }
}

@Composable
fun DnsFilterRoute(onBack: () -> Unit) {
    val viewModel: DnsFilterViewModel = hiltViewModel()
    val info by viewModel.info.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val audit by viewModel.audit.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmStart by remember { mutableStateOf(false) }
    var confirmDownload by remember { mutableStateOf<String?>(null) }
    var allowInput by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    val dns = audit.audit?.findings?.firstOrNull { it.id == "private_dns" }
    // Strict mode findings show the provider hostname as their value.
    val strictDns = dns?.value?.contains('.') == true

    // Started on resume: while the consent dialog closes Android may still treat BLIND-I as in the background.
    var startAfterConsent by remember { mutableStateOf(false) }
    OnResume { if (startAfterConsent) { startAfterConsent = false; viewModel.start() } }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        startAfterConsent = it.resultCode == Activity.RESULT_OK
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::importFile) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            SubScreenHeader(
                "DNS filtering", onBack,
                "Blocks tracker and ad domains for every app, on this device. Uses Android's VPN feature for DNS only.",
            )
        }
        item {
            Column {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (status.running) "Filtering is on" else "Filtering is off", style = MaterialTheme.typography.titleSmall)
                        Note(if (status.running) "${status.blocked} of ${status.queries} lookups blocked since start" else "Nothing is filtered.")
                    }
                    Switch(checked = status.running, onCheckedChange = { on -> if (on) confirmStart = true else viewModel.stop() })
                }
                status.error?.let { Note(it, color = BlindiColors.Critical) }
                if (strictDns) {
                    Note(
                        "Private DNS is set to a provider hostname. Android then sends lookups directly to that provider and bypasses this filter. " +
                            "Set Private DNS to Automatic or Off while filtering.",
                        Modifier.padding(top = 8.dp), color = BlindiColors.Warning,
                    )
                }
            }
        }
        item {
            Column {
                SectionLabel("Allowed lookups go to (encrypted)")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DnsPresets.all.forEach { p ->
                        FilterChip(selected = info.preset == p, onClick = { viewModel.setPreset(p) }, label = { Text(p.name) })
                    }
                }
                Note("${info.preset.blocks}. ${info.preset.operator}. Sent over DNS-over-HTTPS, so your network cannot read it.")
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Block trackers on this phone", modifier = Modifier.weight(1f))
                    Switch(checked = info.blockTrackers, onCheckedChange = viewModel::setBlocking)
                }
            }
        }
        item {
            Column {
                SectionLabel("Blocklists")
                InfoRow("Built-in", "${info.builtin} well-known ad and analytics domains")
                InfoRow("Imported", if (info.imported == 0) "None" else "${info.imported} domains · ${info.importedSource}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { picker.launch(arrayOf("text/*", "application/octet-stream")) }, enabled = !busy) { Text("Import file") }
                    OutlinedButton(onClick = { confirmDownload = BlocklistStore.STEVENBLACK_URL }, enabled = !busy) { Text("Download StevenBlack") }
                }
                OutlinedTextField(
                    value = customUrl, onValueChange = { customUrl = it }, singleLine = true,
                    label = { Text("Other list URL (https://…)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                Row {
                    TextButton(onClick = { confirmDownload = customUrl.trim() }, enabled = !busy && customUrl.trim().startsWith("https://")) { Text("Download") }
                    if (info.imported > 0) TextButton(onClick = viewModel::clearImported) { Text("Remove imported list") }
                }
                if (busy) Note("Working…")
                message?.let { Note(it) }
            }
        }
        item {
            Column {
                SectionLabel("Allowlist")
                Note("Domains here are never blocked, including their subdomains.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = allowInput, onValueChange = { allowInput = it }, singleLine = true,
                        label = { Text("example.com") }, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { if (viewModel.allow(allowInput)) allowInput = "" }) { Text("Allow") }
                }
            }
        }
        items(info.allowlist, key = { "allow_$it" }) { domain ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(domain, style = MonoLabel, modifier = Modifier.weight(1f))
                TextButton(onClick = { viewModel.removeAllowed(domain) }) { Text("Remove") }
            }
        }
        if (status.running) {
            item { SectionLabel("Recently blocked · tap to allow") }
            items(status.recentBlocked.distinct(), key = { "recent_$it" }) { domain ->
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(domain, style = MonoLabel, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.allow(domain) }) { Text("Allow") }
                    }
                    BlindiDivider()
                }
            }
        }
        item {
            Column(Modifier.padding(vertical = 24.dp)) {
                Note(
                    "Android allows one VPN at a time: starting filtering replaces any other VPN, and another VPN app stops it. " +
                        "Only DNS lookups pass through BLIND-I; no other traffic is captured or inspected, and HTTPS content cannot be read. " +
                        "The blocked-domain list is kept in memory only.",
                )
                Note(
                    "On Xiaomi, OPPO, vivo and some Samsung phones, battery optimisation can stop the filter in the background. " +
                        "Set BLIND-I's battery usage to \"No restrictions\" / \"Unrestricted\".",
                    Modifier.padding(top = 8.dp),
                )
                TextButton(onClick = { context.openAppDetails(context.packageName) }) { Text("Open BLIND-I app settings") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (confirmStart) {
        ConfirmDialog(
            title = "Start DNS filtering?",
            sections = listOf(
                ConfirmSection("What happens", "Android asks you to allow a VPN connection. BLIND-I uses it only to answer DNS lookups on this device."),
                ConfirmSection("Other VPNs", "An active VPN from another app will be disconnected."),
                ConfirmSection("If something breaks", "Turn filtering off here or allowlist the domain from \"Recently blocked\"."),
            ),
            confirmLabel = "Continue",
            onConfirm = {
                confirmStart = false
                val intent = VpnService.prepare(context)
                if (intent == null) viewModel.start() else consent.launch(intent)
            },
            onDismiss = { confirmStart = false },
        )
    }
    confirmDownload?.let { url ->
        ConfirmDialog(
            title = "Download blocklist?",
            sections = listOf(
                ConfirmSection("Source", url),
                ConfirmSection("Network use", "BLIND-I connects to this address once to download the list. Nothing about you is sent."),
                ConfirmSection("Safety", "Only HTTPS is accepted. Each line is checked; anything that is not a domain name is ignored."),
            ),
            confirmLabel = "Download",
            onConfirm = {
                confirmDownload = null
                viewModel.download(url)
            },
            onDismiss = { confirmDownload = null },
        )
    }
}
