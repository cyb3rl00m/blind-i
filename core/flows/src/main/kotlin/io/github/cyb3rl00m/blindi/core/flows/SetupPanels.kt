package io.github.cyb3rl00m.blindi.core.flows

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.apps.AlternativeCatalog
import io.github.cyb3rl00m.blindi.core.apps.Vendors
import io.github.cyb3rl00m.blindi.core.model.Vendor
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuManager
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.BlindiCard
import io.github.cyb3rl00m.blindi.core.ui.CardHeader
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.PrimaryButton
import io.github.cyb3rl00m.blindi.core.ui.StepRow
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.tryStart

/** Runs [action] whenever the screen comes back to the foreground, e.g. after visiting Android settings. */
@Composable
fun OnResume(action: () -> Unit) {
    val current by rememberUpdatedState(action)
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) current() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

fun ShizukuStatus.label(): String = when (this) {
    ShizukuStatus.NotInstalled -> "Not installed"
    ShizukuStatus.NotRunning -> "Not running"
    ShizukuStatus.Outdated -> "Update Shizuku"
    ShizukuStatus.PermissionRequired -> "Needs your OK"
    ShizukuStatus.PermissionDenied -> "Denied"
    is ShizukuStatus.Ready -> "Connected"
}

@Composable
fun ShizukuSetupPanel(vendor: Vendor?) {
    val vm: FlowsViewModel = hiltViewModel()
    val status by vm.shizuku.collectAsStateWithLifecycle()
    val context = LocalContext.current
    OnResume { vm.refresh() }
    val installed = status != ShizukuStatus.NotInstalled
    val running = installed && status != ShizukuStatus.NotRunning
    val ready = status is ShizukuStatus.Ready
    val v = vendor ?: Vendor.OTHER

    BlindiCard {
        CardHeader(
            "Shizuku", "Lets BLIND-I disable apps and change system settings through Android's own ADB tools. No root needed.",
            status.label(), if (ready) BlindiColors.Success else BlindiColors.Warning,
        )
        StepRow(1, "Install Shizuku", "Free and open source, from its official website.", done = installed)
        if (!installed) {
            OutlinedButton(onClick = { context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))) }) {
                Text("Download Shizuku")
            }
        }
        StepRow(2, "Turn on Developer options", Vendors.developerOptionsPath(v), done = running)
        StepRow(
            3, "Turn on Wireless debugging",
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "Developer options → Wireless debugging. Stay connected to Wi-Fi."
            else "Android 10 and older: connect a computer and run the ADB command shown in the Shizuku app.",
            done = running,
        )
        if (!running) {
            OutlinedButton(onClick = { context.tryStart(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }) { Text("Open Developer options") }
        }
        StepRow(
            4, "Start Shizuku",
            "Open Shizuku → Start via Wireless debugging → Pairing. Enter the pairing code from Wireless debugging in Shizuku's notification, then tap Start.",
            done = running,
        )
        if (installed && !running) {
            OutlinedButton(onClick = {
                context.packageManager.getLaunchIntentForPackage(ShizukuManager.SHIZUKU_PACKAGE)?.let { context.tryStart(it) }
            }) { Text("Open Shizuku") }
        }
        StepRow(5, "Allow BLIND-I", "Approve BLIND-I in the dialog Shizuku shows.", done = ready)
        when (status) {
            ShizukuStatus.PermissionRequired -> PrimaryButton("Allow BLIND-I", vm::requestShizuku)
            ShizukuStatus.PermissionDenied -> Note(
                "You denied access earlier. Open Shizuku → Authorized apps and switch on BLIND-I.",
                color = BlindiColors.Warning,
            )
            else -> Unit
        }
        Note("On your phone: ${Vendors.shizukuNotes(v)}", Modifier.padding(top = 8.dp))
        Note("Shizuku stops after a reboot. Start it again from the Shizuku app.")
    }
}

private fun Context.isIgnoringBattery(): Boolean =
    getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) == true

/** BLIND-I's own permissions, each with its purpose and a button to grant it. */
@Composable
fun AppPermissionsPanel() {
    val vm: FlowsViewModel = hiltViewModel()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    OnResume { tick++ }
    val vpnConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }

    // Read on every recomposition triggered by tick, so returning from Settings updates the list.
    val installAllowed = tick >= 0 && vm.installer.canInstall()
    val battery = tick >= 0 && context.isIgnoringBattery()
    val vpn = tick >= 0 && VpnService.prepare(context) == null
    val appList = inventory.inventory?.fullVisibility ?: true

    @Composable
    fun Item(title: String, why: String, granted: Boolean, action: (() -> Unit)?) {
        BlindiCard {
            CardHeader(title, why, if (granted) "Granted" else "Needed", if (granted) BlindiColors.Success else BlindiColors.Warning)
            if (!granted && action != null) OutlinedButton(onClick = action, Modifier.padding(top = 8.dp)) { Text("Allow") }
        }
    }

    Column {
        Item("See installed apps", "To find trackers, Google apps and preinstalled bloat. Granted when BLIND-I is installed.", appList, null)
        Item("Install apps", "To install F-Droid after checking its signature. Android asks before every install.", installAllowed) {
            context.tryStart(vm.installer.unknownSourcesIntent())
        }
        Item("Run in the background", "So DNS protection is not stopped by battery saving (important on Xiaomi, OPPO, vivo and Samsung).", battery) {
            @Suppress("BatteryLife") // Required for continuous DNS protection; the user decides in Android's dialog.
            val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
            context.tryStart(direct) || context.tryStart(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        Item("VPN connection", "Used only for on-device encrypted DNS and tracker blocking. No other traffic passes through BLIND-I.", vpn) {
            VpnService.prepare(context)?.let(vpnConsent::launch)
        }
    }
}

@Composable
fun FDroidPanel() {
    val vm: FlowsViewModel = hiltViewModel()
    val state by vm.install.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    OnResume { tick++ }
    val installed = tick >= 0 && (vm.installer.isInstalled() || state == InstallState.Installed)
    val canInstall = tick >= 0 && vm.installer.canInstall()

    BlindiCard {
        CardHeader(
            "F-Droid", "The store for free and open-source apps. Every app is built from source and signed by F-Droid.",
            if (installed) "Installed" else "Not installed", if (installed) BlindiColors.Success else BlindiColors.Warning,
        )
        if (installed) {
            OutlinedButton(onClick = {
                AlternativeCatalog.fdroidClients.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }?.let { context.tryStart(it) }
            }, Modifier.padding(top = 8.dp)) { Text("Open F-Droid") }
            return@BlindiCard
        }
        StepRow(1, "Allow BLIND-I to install apps", "Android asks once. You can turn it off again afterwards.", done = canInstall)
        if (!canInstall) OutlinedButton(onClick = { context.tryStart(vm.installer.unknownSourcesIntent()) }) { Text("Allow installs") }
        StepRow(2, "Download and verify", "From f-droid.org. Installed only if signed with F-Droid's published key.", done = state is InstallState.WaitingForUser)
        StepRow(3, "Confirm in Android's dialog", "Android shows the app and asks you to install it.", done = state == InstallState.Installed)
        when (val s = state) {
            is InstallState.Downloading -> LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            InstallState.Verifying -> Note("Checking F-Droid's signature…")
            InstallState.WaitingForUser -> Note("Confirm the installation in Android's dialog.")
            is InstallState.Failed -> Note(s.message, color = BlindiColors.Critical)
            else -> Unit
        }
        PrimaryButton(
            "Install F-Droid", vm::installFDroid, Modifier.padding(top = 8.dp),
            enabled = canInstall && state !is InstallState.Downloading && state != InstallState.Verifying,
        )
        Note("Signing fingerprint checked: ${FDroidSignature.CERT_SHA256.chunked(4).joinToString(" ")}", Modifier.padding(top = 8.dp))
    }
    AuroraStoreCard(fdroidReady = installed, tick = tick)
}

/** Google Play apps without a Google account: Aurora Store, installed through F-Droid. */
@Composable
private fun AuroraStoreCard(fdroidReady: Boolean, tick: Int) {
    val context = LocalContext.current
    val aurora = AlternativeCatalog.app("com.aurora.store") ?: return
    val have = tick >= 0 && context.isPackageInstalled(aurora.packageName)
    var opened by remember { mutableStateOf<String?>(null) }
    BlindiCard {
        CardHeader(
            aurora.name,
            "Install apps from Google Play without a Google account or Google Play services. Logs in anonymously.",
            if (have) "Installed" else "Optional", if (have) BlindiColors.Success else BlindiColors.TextSecondary,
        )
        Note(aurora.privacyNote, Modifier.padding(top = 4.dp))
        if (have) {
            OutlinedButton(onClick = { context.packageManager.getLaunchIntentForPackage(aurora.packageName)?.let { context.tryStart(it) } }, Modifier.padding(top = 8.dp)) {
                Text("Open Aurora Store")
            }
        } else {
            OutlinedButton(onClick = { opened = context.openInstallSource(aurora) }, Modifier.padding(top = 8.dp), enabled = fdroidReady) {
                Text("Install with F-Droid")
            }
            if (!fdroidReady) Note("Install F-Droid first; Aurora Store comes from F-Droid's verified repository.")
        }
        opened?.let { Note(it) }
    }
}

@Composable
fun VpnAppsPanel() {
    val vm: FlowsViewModel = hiltViewModel()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var opened by remember { mutableStateOf<String?>(null) }
    OnResume { vm.refresh() }
    Column {
        AlternativeCatalog.vpnApps.forEach { app ->
            val have = inventory.inventory?.apps?.any { it.packageName == app.packageName && it.installedForUser } == true
            BlindiCard {
                CardHeader(app.name, app.description, if (have) "Installed" else app.license, if (have) BlindiColors.Success else BlindiColors.TextSecondary)
                Note(app.privacyNote, Modifier.padding(top = 4.dp))
                if (!have) OutlinedButton(onClick = { opened = context.openInstallSource(app) }, Modifier.padding(top = 8.dp)) { Text("Install with F-Droid") }
            }
        }
        opened?.let { Note(it) }
        Note(
            "Android runs one VPN at a time. While a VPN app is on, BLIND-I's on-device DNS protection pauses; " +
                "use the VPN's own ad and tracker blocking (Proton NetShield, Mullvad DNS content blocking).",
            Modifier.padding(top = 8.dp),
        )
    }
}

/** Class name of BLIND-I Home in the minimalist feature module, enabled only on request. */
private const val BLINDI_HOME = "io.github.cyb3rl00m.blindi.feature.minimalist.LauncherActivity"

@Composable
fun LauncherPanel() {
    val vm: FlowsViewModel = hiltViewModel()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val component = ComponentName(context.packageName, BLINDI_HOME)
    var enabled by remember {
        mutableStateOf(context.packageManager.getComponentEnabledSetting(component) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
    }
    var opened by remember { mutableStateOf<String?>(null) }
    OnResume { vm.refresh() }
    val olauncher = AlternativeCatalog.app("app.olauncher")
    val hasOlauncher = inventory.inventory?.apps?.any { it.packageName == "app.olauncher" && it.installedForUser } == true

    Column {
        BlindiCard(selected = enabled) {
            CardHeader("BLIND-I Home", "Built in. Black, text-only: clock, a few favourites and a searchable app list.", if (enabled) "Available" else null, BlindiColors.Success)
            if (!enabled) {
                OutlinedButton(onClick = {
                    context.packageManager.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
                    enabled = true
                }, Modifier.padding(top = 8.dp)) { Text("Use BLIND-I Home") }
            }
        }
        if (olauncher != null) {
            BlindiCard(selected = hasOlauncher) {
                CardHeader(olauncher.name, "Open source, from F-Droid. ${olauncher.description}", if (hasOlauncher) "Installed" else null, BlindiColors.Success)
                if (!hasOlauncher) OutlinedButton(onClick = { opened = context.openInstallSource(olauncher) }, Modifier.padding(top = 8.dp)) { Text("Install with F-Droid") }
            }
        }
        opened?.let { Note(it) }
        AnimatedVisibility(enabled || hasOlauncher) {
            PrimaryButton("Set as home screen", {
                context.tryStart(Intent(Settings.ACTION_HOME_SETTINGS)) || context.tryStart(Intent(Settings.ACTION_SETTINGS))
            }, Modifier.padding(top = 8.dp))
        }
        Note("Android asks which home screen to use. Pick your old one there to switch back at any time.", Modifier.padding(top = 8.dp))
    }
}

@Composable
fun VaultSetupPanel() {
    val vm: FlowsViewModel = hiltViewModel()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var exists by remember { mutableStateOf(vm.vaultExists) }
    if (!exists && message?.startsWith("Vault created") == true) exists = true

    BlindiCard {
        CardHeader(
            "Encrypted vault", "Files, photos, notes and hidden apps behind a passphrase. AES-256-GCM with a key protected by your phone's secure hardware.",
            if (exists) "Ready" else null, BlindiColors.Success,
        )
        if (exists) {
            Note("Open it any time from the Vault tab.", Modifier.padding(top = 8.dp))
            return@BlindiCard
        }
        Note("Use several words. There is no recovery: if you forget it, nobody can open the vault, including you.", Modifier.padding(top = 8.dp))
        listOf("Passphrase" to pass, "Repeat passphrase" to confirm).forEachIndexed { i, (label, value) ->
            OutlinedTextField(
                value = value, onValueChange = { if (i == 0) pass = it else confirm = it }, label = { Text(label) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        message?.let { Note(it, Modifier.padding(top = 8.dp), color = BlindiColors.Warning) }
        PrimaryButton(if (busy) "Creating…" else "Create vault", {
            vm.createVault(pass, confirm)
        }, Modifier.padding(top = 12.dp), enabled = !busy && pass.isNotEmpty())
    }
}

/** Small helper to open a URL. */
fun Context.openUrl(url: String) = tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

@Composable
internal fun ButtonsRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}

@Composable
internal fun SmallAction(text: String, onClick: () -> Unit) = TextButton(onClick = onClick) { Text(text) }
