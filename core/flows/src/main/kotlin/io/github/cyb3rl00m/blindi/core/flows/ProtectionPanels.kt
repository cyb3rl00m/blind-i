package io.github.cyb3rl00m.blindi.core.flows

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.apps.AlternativeCatalog
import io.github.cyb3rl00m.blindi.core.apps.Outcome
import io.github.cyb3rl00m.blindi.core.apps.PrivacyProfile
import io.github.cyb3rl00m.blindi.core.apps.Reversibility
import io.github.cyb3rl00m.blindi.core.apps.Suggestion
import io.github.cyb3rl00m.blindi.core.apps.TrackingCatalog
import io.github.cyb3rl00m.blindi.core.dnsfilter.DnsPresets
import io.github.cyb3rl00m.blindi.core.dnsfilter.SecureDnsMode
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.BlindiCard
import io.github.cyb3rl00m.blindi.core.ui.CardHeader
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.PrimaryButton
import io.github.cyb3rl00m.blindi.core.ui.openAppDetails
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.tryStart

/** One-tap encrypted DNS from a list of free providers. Works with or without Shizuku. */
@Composable
fun SecureDnsPanel() {
    val vm: FlowsViewModel = hiltViewModel()
    val info by vm.dnsInfo.collectAsStateWithLifecycle()
    val status by vm.dnsStatus.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val audit by vm.audit.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var preset by remember(info.preset) { mutableStateOf(info.preset) }
    var block by remember(info.blockTrackers) { mutableStateOf(info.blockTrackers) }
    val ready = shizuku is ShizukuStatus.Ready
    val mode = vm.secureDns.modeFor(block, ready)
    // Applied on resume, not in the result callback: Android may still count BLIND-I as in the background
    // while its consent dialog closes, and then refuses to start the DNS service.
    var applyAfterConsent by remember { mutableStateOf(false) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        applyAfterConsent = it.resultCode == Activity.RESULT_OK
    }
    OnResume {
        if (applyAfterConsent) {
            applyAfterConsent = false
            vm.applyDns(preset, block)
        }
    }
    val privateDns = audit.audit?.findings?.firstOrNull { it.id == "private_dns" }

    BlindiCard {
        val (statusText, color) = when {
            status.running -> "On" to BlindiColors.Success
            privateDns?.value?.contains('.') == true -> "Private DNS" to BlindiColors.Success
            else -> "Off" to BlindiColors.Warning
        }
        CardHeader("Secure DNS", "Hides which sites you visit from your network and blocks trackers. Free providers only.", statusText, color)
        when {
            status.running -> Note("${status.provider} over encrypted DNS" + if (status.blocking) " · ${status.blocked} lookups blocked" else "", Modifier.padding(top = 4.dp))
            privateDns?.value?.contains('.') == true -> Note("Android Private DNS: ${privateDns.value}", Modifier.padding(top = 4.dp))
        }
        status.error?.let { Note(it, Modifier.padding(top = 4.dp), color = BlindiColors.Critical) }
    }
    DnsPresets.all.forEach { p ->
        BlindiCard(selected = p == preset, onClick = { preset = p }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = p == preset, onClick = { preset = p })
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                    Note("${p.blocks} · ${p.operator}")
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Block trackers on this phone", style = MaterialTheme.typography.titleSmall)
            Note("Adds BLIND-I's blocklist on top of the provider's filtering.")
        }
        Switch(checked = block, onCheckedChange = { block = it })
    }
    Note(
        when (mode) {
            SecureDnsMode.PRIVATE_DNS -> "BLIND-I will set ${preset.hostname} as Android's Private DNS (DNS-over-TLS) through Shizuku. No VPN is used."
            SecureDnsMode.ON_DEVICE -> "BLIND-I will run encrypted DNS (DNS-over-HTTPS) on your phone through Android's VPN feature. " +
                "Only DNS passes through it. Android asks you to allow this once."
        },
    )
    message?.let { Note(it, Modifier.padding(top = 8.dp), color = BlindiColors.Warning) }
    PrimaryButton(if (busy) "Applying…" else "Protect with ${preset.name}", {
        val intent = if (mode == SecureDnsMode.ON_DEVICE) vm.secureDns.vpnConsentIntent() else null
        if (intent != null) consent.launch(intent) else vm.applyDns(preset, block)
    }, Modifier.padding(top = 12.dp), enabled = !busy)
    if (status.running) TextButton(onClick = vm::stopDns) { Text("Turn off on-device protection") }
}

/** Data-collection and ad services found on this phone, disabled by the user's choice. */
@Composable
fun TrackingPanel(onSetUpShizuku: () -> Unit) {
    val vm: FlowsViewModel = hiltViewModel()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val items = TrackingCatalog.scan(inventory.inventory?.apps.orEmpty())
    var selected by remember(items.size) { mutableStateOf(items.filter { it.preselected }.map { it.packageName }.toSet()) }
    var confirm by remember { mutableStateOf(false) }
    val ready = shizuku is ShizukuStatus.Ready
    val sdkApps = inventory.inventory?.apps.orEmpty().count { it.installedForUser && it.hasProfilingTrackers }

    BlindiCard {
        CardHeader(
            "Tracking on this phone",
            if (inventory.scanning) "Scanning…" else "${items.size} tracking services found. $sdkApps apps contain tracker SDKs (blocked by Secure DNS tracker blocking).",
        )
    }
    items.forEach { item ->
        val on = item.packageName in selected
        BlindiCard(selected = on, onClick = { selected = if (on) selected - item.packageName else selected + item.packageName }) {
            Row(verticalAlignment = Alignment.Top) {
                Checkbox(checked = on, onCheckedChange = { selected = if (it) selected + item.packageName else selected - item.packageName })
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Note("${item.kind.label}. ${item.why}")
                    Note("If disabled: ${item.consequence}", color = if (item.expert) BlindiColors.Warning else BlindiColors.TextSecondary)
                }
            }
        }
    }
    BlindiCard {
        CardHeader("Advertising ID", "Google gives every phone an ID that apps use to track you for ads. Delete it in Google's settings.")
        OutlinedButton(onClick = {
            context.tryStart(Intent("com.google.android.gms.settings.ADS_PRIVACY")) || context.tryStart(Intent(Settings.ACTION_PRIVACY_SETTINGS))
        }, Modifier.padding(top = 8.dp)) { Text("Open ad settings") }
        TextButton(onClick = { context.openUrl("https://myaccount.google.com/activitycontrols") }) { Text("Turn off Google activity history") }
    }
    message?.let { Note(it, color = BlindiColors.Warning) }
    if (ready) {
        PrimaryButton(if (busy) "Disabling…" else "Disable ${selected.size} selected", { confirm = true }, Modifier.padding(top = 8.dp), enabled = !busy && selected.isNotEmpty())
    } else {
        Note("Disabling system services needs Shizuku. Without it, Secure DNS still blocks their tracking traffic.")
        OutlinedButton(onClick = onSetUpShizuku) { Text("Set up Shizuku") }
    }

    if (confirm) {
        val chosen = items.filter { it.packageName in selected }
        ConfirmDialog(
            title = "Disable ${chosen.size} services?",
            sections = listOf(
                ConfirmSection("Services", chosen.joinToString("\n") { "• ${it.name}" }),
                ConfirmSection("What may stop working", chosen.filter { it.expert }.joinToString("\n") { "• ${it.name}: ${it.consequence}" }.ifEmpty { "Nothing important." }),
                ConfirmSection("How to undo", "Settings → Change history → Undo, or Android Settings → Apps → the service → Enable."),
            ),
            confirmLabel = "Disable",
            acknowledgement = if (chosen.any { it.expert }) "I understand Google services and apps that need them will stop working" else null,
            onConfirm = {
                confirm = false
                vm.disableTracking(chosen)
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
fun ProfilePickerPanel(onSetUpShizuku: () -> Unit) {
    val vm: FlowsViewModel = hiltViewModel()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    var profile by remember { mutableStateOf(vm.prefs.profile ?: PrivacyProfile.BALANCED) }
    var confirm by remember { mutableStateOf(false) }
    val plan = remember(profile, inventory.inventory, shizuku) { vm.plan(profile) }
    val ready = shizuku is ShizukuStatus.Ready
    val chosen = plan?.changes?.filter { it.preselected }.orEmpty()

    PrivacyProfile.entries.forEach { p ->
        BlindiCard(selected = p == profile, onClick = { profile = p; vm.chooseProfile(p) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = p == profile, onClick = { profile = p; vm.chooseProfile(p) })
                Column(Modifier.weight(1f)) {
                    Text(p.title, style = MaterialTheme.typography.titleSmall)
                    Note(p.summary)
                }
            }
            AnimatedVisibility(p == profile && plan != null) {
                Note(
                    "For this phone: ${plan?.changes?.size ?: 0} changes BLIND-I can apply, ${plan?.manual?.size ?: 0} recommendations" +
                        (plan?.unsupported?.size?.takeIf { it > 0 }?.let { ", $it need Shizuku" } ?: "") + ".",
                    Modifier.padding(top = 8.dp, start = 12.dp),
                )
            }
        }
    }
    if (ready) {
        PrimaryButton(if (busy) "Applying…" else "Apply ${chosen.size} safe changes", { confirm = true }, Modifier.padding(top = 8.dp), enabled = !busy && chosen.isNotEmpty())
        Note("Changes with uncertain side effects are not applied here. Review them in Privacy → Profiles.")
    } else {
        Note("Your choice is saved. Applying changes needs Shizuku.")
        OutlinedButton(onClick = onSetUpShizuku) { Text("Set up Shizuku") }
    }
    results.takeLast(6).forEach { Note("${it.title}: ${it.message}", color = if (it.outcome == Outcome.SUCCESS) BlindiColors.Success else BlindiColors.Warning) }

    if (confirm) {
        ConfirmDialog(
            title = "Apply ${profile.title}?",
            sections = listOf(
                ConfirmSection("Changes", chosen.joinToString("\n") { "• ${it.title}" }),
                ConfirmSection("Reversible", if (chosen.all { it.reversibility == Reversibility.REVERSIBLE }) "All of them, from Settings → Change history." else "See each item."),
            ),
            confirmLabel = "Apply",
            onConfirm = {
                confirm = false
                vm.applyProfile(profile, chosen)
            },
            onDismiss = { confirm = false },
        )
    }
}

private enum class ReplaceStep { INSTALL, SET_DEFAULT, REMOVE, DONE }

/** Categories where Android must be told to use the new app before the old one goes away. */
private val defaultRoleCategories = setOf("Browser", "Phone", "Messages", "Keyboard")

/** Where a started replacement is: waiting for the new app, or waiting for the default-app choice. */
private enum class Pending { INSTALL, DEFAULT }

/**
 * "Replace": one tap starts the chain. Install the open-source app through F-Droid; when the user
 * comes back and it is installed, make it the default where needed, then remove the old app.
 * The old app is removed only after the new one is installed, and only with Android's or BLIND-I's confirmation.
 */
@Composable
fun ReplaceAppsPanel(onSetUpShizuku: () -> Unit) {
    val vm: FlowsViewModel = hiltViewModel()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    OnResume { vm.refresh() }
    val apps = inventory.inventory?.apps.orEmpty()
    val suggestions = AlternativeCatalog.suggestions(apps)
    var kept by remember { mutableStateOf(setOf<String>()) }
    var choice by remember { mutableStateOf(mapOf<String, String>()) }
    var defaultsVisited by remember { mutableStateOf(setOf<String>()) }
    var removeTarget by remember { mutableStateOf<InstalledApp?>(null) }
    var opened by remember { mutableStateOf<String?>(null) }
    // Old package → (new package, stage) for replacements the user started.
    var pending by remember { mutableStateOf(mapOf<String, Pair<String, Pending>>()) }
    val fdroid = remember(inventory) { vm.installer.isInstalled() }
    LaunchedEffect(Unit) { vm.clearMessage() }

    // Asked directly, because the inventory rescan after returning from F-Droid can take a few seconds.
    fun installed(pkg: String) = context.isPackageInstalled(pkg) || apps.any { it.packageName == pkg && it.installedForUser }

    fun needsDefault(category: String) = category in defaultRoleCategories

    fun openDefaults(category: String) {
        val target = if (category == "Keyboard") Settings.ACTION_INPUT_METHOD_SETTINGS else Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
        context.tryStart(Intent(target)) || context.tryStart(Intent(Settings.ACTION_SETTINGS))
    }

    fun remove(app: InstalledApp) {
        when {
            !app.isSystem -> context.tryStart(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")))
            shizuku is ShizukuStatus.Ready -> removeTarget = app
            else -> context.openAppDetails(app.packageName)
        }
    }

    // Continue started replacements each time the user comes back to BLIND-I.
    OnResume {
        pending.forEach { (old, entry) ->
            val (alt, stage) = entry
            val app = apps.firstOrNull { it.packageName == old } ?: return@forEach
            val category = AlternativeCatalog.replacementFor(old)?.category.orEmpty()
            when {
                stage == Pending.INSTALL && !installed(alt) -> Unit
                stage == Pending.INSTALL && needsDefault(category) -> {
                    pending = pending + (old to (alt to Pending.DEFAULT))
                    defaultsVisited = defaultsVisited + old
                    openDefaults(category)
                    return@OnResume
                }
                else -> {
                    pending = pending - old
                    remove(app)
                    return@OnResume
                }
            }
        }
    }

    if (suggestions.isEmpty()) {
        Note(if (inventory.scanning) "Scanning your apps…" else "No proprietary app with a known open-source replacement is active.")
    }
    if (!fdroid && suggestions.isNotEmpty()) Note("Install F-Droid first: replacements are installed through it.", color = BlindiColors.Warning)
    suggestions.filter { it.installed.packageName !in kept }.forEach { s: Suggestion -> key(s.installed.packageName) {
        val options = (s.alternatives + AlternativeCatalog.inCategory(s.replacement.category)).distinctBy { it.packageName }
        val alt = options.firstOrNull { it.packageName == choice[s.installed.packageName] } ?: options.first()
        val altInstalled = installed(alt.packageName)
        val needsDefault = s.replacement.category in defaultRoleCategories && s.installed.packageName !in defaultsVisited
        val step = when {
            !altInstalled -> ReplaceStep.INSTALL
            !(s.installed.enabled && s.installed.installedForUser) -> ReplaceStep.DONE
            needsDefault -> ReplaceStep.SET_DEFAULT
            else -> ReplaceStep.REMOVE
        }
        var showOptions by remember { mutableStateOf(false) }
        BlindiCard(selected = step == ReplaceStep.DONE) {
            CardHeader(
                "${s.installed.label} → ${alt.name}",
                "${s.replacement.category}. ${alt.description}",
                when (step) {
                    ReplaceStep.INSTALL -> null
                    ReplaceStep.SET_DEFAULT, ReplaceStep.REMOVE -> "Step 2 of 2"
                    ReplaceStep.DONE -> "Replaced"
                },
                if (step == ReplaceStep.DONE) BlindiColors.Success else BlindiColors.Warning,
            )
            Note("${alt.license}${if (alt.openSource) "" else " (source-available, not open source)"} · ${alt.privacyNote}", Modifier.padding(top = 4.dp))
            when (step) {
                ReplaceStep.INSTALL -> {
                    PrimaryButton("Replace", {
                        pending = pending + (s.installed.packageName to (alt.packageName to Pending.INSTALL))
                        opened = context.openInstallSource(alt)
                    }, Modifier.padding(top = 8.dp), enabled = fdroid)
                    Note(
                        if (s.installed.packageName in pending) "Install ${alt.name} in F-Droid, then come back: BLIND-I removes ${s.installed.label} next."
                        else "Installs ${alt.name} through F-Droid, then removes ${s.installed.label}.",
                    )
                }
                ReplaceStep.SET_DEFAULT -> {
                    PrimaryButton("Make ${alt.name} the default", {
                        pending = pending + (s.installed.packageName to (alt.packageName to Pending.DEFAULT))
                        defaultsVisited = defaultsVisited + s.installed.packageName
                        openDefaults(s.replacement.category)
                    }, Modifier.padding(top = 8.dp))
                    Note("Choose ${alt.name} in Android's default apps. When you come back, BLIND-I removes ${s.installed.label}.")
                }
                ReplaceStep.REMOVE -> PrimaryButton("Remove ${s.installed.label}", { remove(s.installed) }, Modifier.padding(top = 8.dp))
                ReplaceStep.DONE -> Note("${s.installed.label} is removed. ${alt.name} took its place.", color = BlindiColors.Success)
            }
            if (step == ReplaceStep.REMOVE && s.installed.isSystem && shizuku !is ShizukuStatus.Ready) {
                Note("${s.installed.label} is preinstalled. Without Shizuku, Android only lets you disable it in its settings page.")
                TextButton(onClick = onSetUpShizuku) { Text("Set up Shizuku") }
            }
            Row {
                if (options.size > 1 && step == ReplaceStep.INSTALL) TextButton(onClick = { showOptions = !showOptions }) { Text("Other options") }
                if (step == ReplaceStep.INSTALL) TextButton(onClick = { remove(s.installed) }) { Text("Remove now") }
                TextButton(onClick = { kept = kept + s.installed.packageName }) { Text("Keep ${s.installed.label}") }
            }
            AnimatedVisibility(showOptions) {
                Column {
                    options.forEach { o ->
                        Row(
                            Modifier.fillMaxWidth().clickable { choice = choice + (s.installed.packageName to o.packageName); showOptions = false }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = o == alt, onClick = null)
                            Column(Modifier.weight(1f)) {
                                Text(o.name, style = MaterialTheme.typography.titleSmall)
                                Note(o.description)
                            }
                        }
                    }
                }
            }
        }
    } }
    opened?.let { Note(it) }
    message?.let { Note(it, color = BlindiColors.Warning) }

    removeTarget?.let { app ->
        ConfirmDialog(
            title = "Remove ${app.label}?",
            sections = listOf(
                ConfirmSection("What happens", "${app.label} is uninstalled for your user. Its data is kept, so it can be restored."),
                ConfirmSection("If something breaks", app.classification.consequence),
                ConfirmSection("How to undo", "Settings → Change history → Undo. A factory reset also restores it."),
            ),
            confirmLabel = "Remove",
            onConfirm = {
                removeTarget = null
                vm.removeSystemApp(app.packageName)
            },
            onDismiss = { removeTarget = null },
        )
    }
}
