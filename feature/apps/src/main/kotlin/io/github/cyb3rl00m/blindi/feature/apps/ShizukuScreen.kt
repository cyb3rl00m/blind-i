package io.github.cyb3rl00m.blindi.feature.apps

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.apps.Vendors
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuManager
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.InfoRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.tryStart

fun ShizukuStatus.describe(): String = when (this) {
    ShizukuStatus.NotInstalled -> "Not installed"
    ShizukuStatus.NotRunning -> "Installed, not running"
    ShizukuStatus.Outdated -> "Shizuku is too old (needs version 11 or newer)"
    ShizukuStatus.PermissionRequired -> "Running, BLIND-I not authorised yet"
    ShizukuStatus.PermissionDenied -> "Running, authorisation denied"
    is ShizukuStatus.Ready -> "Connected as $identity · server v$version"
}

@Composable
fun ShizukuRoute(onBack: () -> Unit) {
    val actions: PackageActionsViewModel = hiltViewModel()
    val apps: AppsViewModel = hiltViewModel()
    val status by actions.shizuku.collectAsStateWithLifecycle()
    val inventory by apps.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val vendor = inventory.inventory?.vendor

    // Re-check when the user returns from the Shizuku app or developer settings.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) actions.refreshShizuku() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            SubScreenHeader(
                "Shizuku", onBack,
                "Shizuku lets BLIND-I use ADB-level system APIs without root. BLIND-I stays fully usable without it.",
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Status")
                Text(status.describe())
                when (status) {
                    ShizukuStatus.NotInstalled -> OutlinedButton(onClick = {
                        context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
                    }) { Text("Get Shizuku (official site)") }
                    ShizukuStatus.PermissionRequired -> OutlinedButton(onClick = actions::requestShizukuPermission) {
                        Text("Authorise BLIND-I")
                    }
                    ShizukuStatus.PermissionDenied -> Note(
                        "You denied access earlier. Android does not let BLIND-I ask again: open Shizuku → Authorized apps → enable BLIND-I.",
                        color = BlindiColors.Warning,
                    )
                    else -> Unit
                }
                if (status != ShizukuStatus.NotInstalled) {
                    OutlinedButton(onClick = {
                        context.packageManager.getLaunchIntentForPackage(ShizukuManager.SHIZUKU_PACKAGE)?.let { context.tryStart(it) }
                    }) { Text("Open Shizuku") }
                }
                OutlinedButton(onClick = {
                    context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(ShizukuManager.SETUP_GUIDE)))
                }) { Text("Setup guide") }
            }
        }
        item {
            Column {
                SectionLabel("On your phone")
                Note(vendor?.let { "${it.displayName}: ${Vendors.shizukuNotes(it)}" } ?: "Run a scan to see manufacturer notes.")
                Note("Shizuku usually runs with ADB identity, which is less than root. It stops after a reboot unless the phone is rooted.", Modifier.padding(top = 8.dp))
            }
        }
        item {
            Column {
                SectionLabel("What Shizuku enables in BLIND-I")
                listOf(
                    "Disable and re-enable preinstalled apps" to "pm disable-user / pm enable",
                    "Uninstall for the current user and restore" to "pm uninstall -k --user / pm install-existing",
                    "Revoke runtime permissions" to "pm revoke",
                    "Set Private DNS" to "settings put global private_dns_mode",
                ).forEach { (what, how) ->
                    InfoRow(what, how, mono = true)
                    BlindiDivider()
                }
                Note(
                    "Every change asks for confirmation, is recorded in Settings → Change history and can be undone there. " +
                        "BLIND-I never runs arbitrary commands and never requires root.",
                    Modifier.padding(top = 12.dp),
                )
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
