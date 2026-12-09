package io.github.cyb3rl00m.blindi.feature.security

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.device.AuditState
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import io.github.cyb3rl00m.blindi.core.model.Verification
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.FindingRow
import io.github.cyb3rl00m.blindi.core.ui.HubRow
import io.github.cyb3rl00m.blindi.core.ui.InfoRow
import io.github.cyb3rl00m.blindi.core.ui.ScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.rememberFindingActionHandler
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SecurityViewModel @Inject constructor(
    private val repository: DeviceAuditRepository,
) : ViewModel() {
    val state: StateFlow<AuditState> = repository.state

    init {
        val current = repository.state.value
        if (current.audit == null && !current.scanning) scan()
    }

    fun scan() {
        viewModelScope.launch { repository.refresh() }
    }
}

private val verificationMeaning = listOf(
    Verification.VERIFIED to "Reported by a public Android API.",
    Verification.DETECTED to "Observed indirectly, for example an installed package.",
    Verification.INFERRED to "Derived from other facts; may be wrong.",
    Verification.UNKNOWN to "BLIND-I tried and could not read it.",
    Verification.UNSUPPORTED to "Not available on this device or not built yet.",
)

/** Checks a normal app cannot perform today; listed so the audit does not look more complete than it is. */
private val notChecked = listOf(
    "Bootloader and verified boot state" to "Not exposed to ordinary apps. Requires hardware attestation (investigated later).",
    "Wireless debugging" to "No public API reports it. Check Developer options yourself.",
    "App permissions and trackers" to "Not part of this audit. See Privacy → Permission audit and Trackers.",
)

@Composable
fun SecurityRoute(onOpenVault: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SecurityViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    SecurityScreen(state, viewModel::scan, onOpenVault, modifier)
}

@Composable
fun SecurityScreen(state: AuditState, onScan: () -> Unit, onOpenVault: () -> Unit, modifier: Modifier = Modifier) {
    val onAction = rememberFindingActionHandler()
    val findings = state.audit?.findings.orEmpty()

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item { ScreenHeader("Security", "Device security audit and encrypted file vault.") }
        item { HubRow("Encrypted vault", "Keep selected files encrypted with a passphrase", onOpenVault) }
        item {
            Column {
                TextButton(onClick = onScan, enabled = !state.scanning) {
                    Text(if (state.scanning) "Scanning…" else "Scan again")
                }
                state.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BlindiColors.Critical) }
            }
        }
        item { SectionLabel("Checks") }
        if (findings.isEmpty() && !state.scanning) {
            item {
                Text("No scan results yet.", style = MaterialTheme.typography.bodySmall, color = BlindiColors.TextSecondary)
            }
        }
        items(findings, key = { it.id }) { finding ->
            Column {
                FindingRow(finding = finding, expanded = true, onAction = onAction)
                BlindiDivider()
            }
        }
        item { SectionLabel("Not checked") }
        items(notChecked, key = { it.first }) { (name, reason) ->
            Column {
                InfoRow(name, reason)
                BlindiDivider()
            }
        }
        item { SectionLabel("How to read the tags") }
        items(verificationMeaning, key = { it.first.name }) { (verification, meaning) ->
            InfoRow(verification.name, meaning)
        }
        item { Spacer(Modifier.height(32.dp)) }
    }
}
