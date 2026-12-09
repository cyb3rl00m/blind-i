package io.github.cyb3rl00m.blindi.feature.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.apps.ActionOutcome
import io.github.cyb3rl00m.blindi.core.apps.Outcome
import io.github.cyb3rl00m.blindi.core.apps.PackageAction
import io.github.cyb3rl00m.blindi.core.apps.PackageOperations
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.PermissionGrant
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PackageActionsViewModel @Inject constructor(
    private val operations: PackageOperations,
    private val gateway: PrivilegedGateway,
) : ViewModel() {
    val shizuku: StateFlow<ShizukuStatus> = gateway.status

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _result = MutableStateFlow<ActionOutcome?>(null)
    val result: StateFlow<ActionOutcome?> = _result.asStateFlow()

    init {
        gateway.refreshStatus()
    }

    fun actionsFor(app: InstalledApp) = operations.availableActions(app)

    fun refreshShizuku() = gateway.refreshStatus()

    fun requestShizukuPermission() = gateway.requestPermission()

    fun perform(app: InstalledApp, action: PackageAction) = launchAction { operations.perform(app.packageName, action) }

    fun revoke(app: InstalledApp, permission: String) = launchAction { operations.revoke(app.packageName, permission) }

    private fun launchAction(block: suspend () -> ActionOutcome) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _result.value = try { block() } finally { _busy.value = false }
        }
    }
}

private sealed interface Pending {
    data class Change(val action: PackageAction) : Pending
    data class Revoke(val grant: PermissionGrant) : Pending
}

/** Privileged actions for one package, each behind an informed-consent dialog. */
@Composable
fun PackageActionsSection(app: InstalledApp, onOpenShizuku: () -> Unit) {
    val viewModel: PackageActionsViewModel = hiltViewModel()
    val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<Pending?>(null) }
    val ready = shizuku is ShizukuStatus.Ready
    val actions = viewModel.actionsFor(app)
    val revocable = app.sensitivePermissions.filter { it.granted }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (app.classification.risk == RiskClass.CRITICAL) {
            Note("BLIND-I offers no disable or uninstall action for critical components.", color = BlindiColors.Critical)
        }
        if (!ready && (actions.isNotEmpty() || revocable.isNotEmpty())) {
            Note("Disabling, removing and revoking need Shizuku (no root required).")
            TextButton(onClick = onOpenShizuku) { Text("Set up Shizuku") }
        }
        if (ready) {
            actions.forEach { action ->
                OutlinedButton(onClick = { pending = Pending.Change(action) }, enabled = !busy) { Text(action.verb) }
            }
            revocable.forEach { grant ->
                OutlinedButton(onClick = { pending = Pending.Revoke(grant) }, enabled = !busy) {
                    Text("Revoke ${grant.permission.removePrefix("android.permission.")}")
                }
            }
        }
        if (busy) Note("Working…")
        result?.let {
            Note(it.message, color = if (it.outcome == Outcome.SUCCESS) BlindiColors.Success else BlindiColors.Warning)
        }
    }

    when (val p = pending) {
        is Pending.Change -> {
            val risk = app.classification.risk
            ConfirmDialog(
                title = "${p.action.verb} ${app.label}?",
                sections = listOfNotNull(
                    ConfirmSection("Package", app.packageName),
                    ConfirmSection("Risk", risk.label),
                    ConfirmSection("What it does", app.classification.purpose),
                    if (p.action.destructive) ConfirmSection("What may stop working", app.classification.consequence) else null,
                    ConfirmSection("How to undo", PackageOperations.guidance(p.action, app.packageName)),
                ),
                confirmLabel = p.action.verb,
                acknowledgement = if (p.action.destructive && risk != RiskClass.SAFE_CANDIDATE) {
                    "I understand features may stop working"
                } else {
                    null
                },
                onConfirm = {
                    pending = null
                    viewModel.perform(app, p.action)
                },
                onDismiss = { pending = null },
            )
        }
        is Pending.Revoke -> ConfirmDialog(
            title = "Revoke ${p.grant.group.label}?",
            sections = listOf(
                ConfirmSection("Permission", p.grant.permission),
                ConfirmSection("Effect", "${app.label} loses this access. It may ask again or stop some features."),
                ConfirmSection("How to undo", "Grant it again in Android Settings → Apps → ${app.label} → Permissions."),
            ),
            confirmLabel = "Revoke",
            onConfirm = {
                pending = null
                viewModel.revoke(app, p.grant.permission)
            },
            onDismiss = { pending = null },
        )
        null -> Unit
    }
}
