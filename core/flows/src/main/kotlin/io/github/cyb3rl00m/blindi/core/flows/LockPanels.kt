package io.github.cyb3rl00m.blindi.core.flows

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.BlindiCard
import io.github.cyb3rl00m.blindi.core.ui.CardHeader
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.PrimaryButton
import io.github.cyb3rl00m.blindi.core.ui.drawBlindiMark
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel
import io.github.cyb3rl00m.blindi.core.ui.tryStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class LockViewModel @Inject constructor(
    val store: LockStore,
    val appLock: AppLockManager,
    private val apps: AppInventoryRepository,
    gateway: PrivilegedGateway,
) : ViewModel() {
    val shizuku: StateFlow<ShizukuStatus> = gateway.status
    val inventory = apps.state
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** Bumped after every settings change so screens re-read the store. */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    init {
        if (apps.state.value.inventory == null && !apps.state.value.scanning) viewModelScope.launch { apps.refresh() }
    }

    fun changed() {
        _version.value++
    }

    fun setPin(pin: String, confirm: String): Boolean {
        PinHash.problem(pin, confirm)?.let { _message.value = it; return false }
        viewModelScope.launch {
            _busy.value = true
            withContext(Dispatchers.Default) { store.setPin(pin) }
            _busy.value = false
            _message.value = "PIN saved."
            changed()
        }
        return true
    }

    fun saveLocked(packages: Set<String>, mode: LockMode) {
        viewModelScope.launch {
            _busy.value = true
            store.appsMode = mode
            _message.value = appLock.setLocked(packages)
            _busy.value = false
            changed()
        }
    }

    fun open(pkg: String) {
        viewModelScope.launch { _message.value = appLock.open(pkg) }
    }
}

/** Full-screen PIN pad with an optional fingerprint prompt. Used for BLIND-I itself and for App Lock. */
@Composable
fun UnlockScreen(title: String, subtitle: String, allowBiometric: Boolean, store: LockStore, onUnlocked: () -> Unit, onCancel: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val bio = allowBiometric && Biometric.available(context)
    val promptBio = { Biometric.prompt(context, title, subtitle, onUnlocked) }
    LaunchedEffect(Unit) { if (bio) promptBio() }

    fun submit() {
        if (pin.length < 4 || checking) return
        checking = true
        val attempt = pin
        scope.launch {
            val result = withContext(Dispatchers.Default) { store.check(attempt) }
            checking = false
            pin = ""
            when (result) {
                PinResult.Ok -> onUnlocked()
                is PinResult.Wrong -> {
                    error = if (result.lockedUntil > System.currentTimeMillis()) {
                        "Wrong PIN. Try again after ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(result.lockedUntil))}."
                    } else "Wrong PIN."
                    for (x in listOf(18f, -14f, 9f, -5f, 0f)) shake.animateTo(x, tween(55))
                }
                is PinResult.LockedOut -> error = "Too many attempts. Try again after ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(result.until))}."
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(BlindiColors.Background).safeDrawingPadding().padding(24.dp).testTag("unlock"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.6f))
        Canvas(Modifier.size(56.dp)) { drawBlindiMark(open = 1f, slash = 1f) }
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 20.dp), textAlign = TextAlign.Center)
        Note(subtitle, Modifier.padding(top = 6.dp))
        Row(Modifier.padding(vertical = 28.dp).offset { IntOffset(shake.value.dp.roundToPx(), 0) }, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(maxOf(4, pin.length)) { i ->
                Box(
                    Modifier.size(14.dp).border(1.dp, BlindiColors.TextPrimary, CircleShape)
                        .background(if (i < pin.length) BlindiColors.TextPrimary else BlindiColors.Background, CircleShape),
                )
            }
        }
        error?.let { Note(it, color = BlindiColors.Critical) }
        Spacer(Modifier.weight(0.4f))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK")
        keys.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { key ->
                    Box(
                        Modifier.size(72.dp).clickable(enabled = !checking) {
                            when (key) {
                                "⌫" -> pin = pin.dropLast(1)
                                "OK" -> submit()
                                else -> if (pin.length < 12) pin += key
                            }
                        }.testTag("key_$key"),
                        contentAlignment = Alignment.Center,
                    ) { Text(key, style = if (key.length == 1 && key[0].isDigit()) MaterialTheme.typography.headlineSmall else MonoLabel) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (onCancel != null) TextButton(onClick = onCancel) { Text("Cancel") } else Spacer(Modifier.size(1.dp))
            if (bio) TextButton(onClick = promptBio) { Text("Use fingerprint") }
        }
    }
}

@Composable
private fun PinFields(onSave: (String, String) -> Unit, busy: Boolean, label: String) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val options = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
    OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(12) }, label = { Text("New PIN (4–12 digits)") }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = options, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    OutlinedTextField(confirm, { confirm = it.filter(Char::isDigit).take(12) }, label = { Text("Repeat PIN") }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = options, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    PrimaryButton(label, { onSave(pin, confirm) }, Modifier.padding(top = 12.dp), enabled = !busy && pin.length >= 4)
}

@Composable
private fun ModeChoice(selected: LockMode, onSelect: (LockMode) -> Unit) {
    val bio = Biometric.available(LocalContext.current)
    LockMode.entries.forEach { mode ->
        Row(Modifier.fillMaxWidth().clickable(enabled = bio || mode == LockMode.PIN) { onSelect(mode) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected == mode, onClick = null, enabled = bio || mode == LockMode.PIN)
            Text(mode.label, Modifier.padding(start = 8.dp), color = if (bio || mode == LockMode.PIN) BlindiColors.TextPrimary else BlindiColors.TextSecondary)
        }
    }
    if (!bio) Note("No fingerprint is set up on this phone, or Android is older than 9. Add one in Android settings to use it here.")
}

/** Lock BLIND-I itself with a PIN, optionally with fingerprint. Used in setup and in Settings. */
@Composable
fun BlindiLockPanel() {
    val vm: LockViewModel = hiltViewModel()
    val version by vm.version.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val store = vm.store
    val enabled = version >= 0 && store.blindiLockEnabled
    var changing by remember { mutableStateOf(false) }

    BlindiCard {
        CardHeader(
            "Lock BLIND-I", "Asks for your PIN or fingerprint when BLIND-I opens or has been away for 30 seconds.",
            if (enabled) "On" else "Off", if (enabled) BlindiColors.Success else BlindiColors.TextSecondary,
        )
        if (!store.hasPin || changing) {
            PinFields({ pin, confirm ->
                if (vm.setPin(pin, confirm)) {
                    changing = false
                    store.blindiLockEnabled = true
                    vm.changed()
                }
            }, busy, if (changing) "Save new PIN" else "Set PIN and lock BLIND-I")
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Lock BLIND-I", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Switch(checked = enabled, onCheckedChange = { store.blindiLockEnabled = it; vm.changed() }, modifier = Modifier.testTag("blindi_lock_switch"))
            }
            if (enabled) ModeChoice(store.blindiMode) { store.blindiMode = it; vm.changed() }
            Row {
                TextButton(onClick = { changing = true }) { Text("Change PIN") }
                if (store.lockedApps.isEmpty()) TextButton(onClick = { store.removePin(); vm.changed() }) { Text("Remove PIN") }
            }
        }
        message?.let { Note(it, Modifier.padding(top = 4.dp), color = BlindiColors.Warning) }
    }
}

/**
 * App Lock: choose apps with checkboxes, then PIN only or PIN or fingerprint. Locked apps are suspended and
 * stopped through Shizuku, so Android does not run them at all until they are opened from here.
 */
@Composable
fun AppLockPanel(onSetUpShizuku: () -> Unit) {
    val vm: LockViewModel = hiltViewModel()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val version by vm.version.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val store = vm.store
    var selected by remember(version) { mutableStateOf(store.lockedApps) }
    var mode by remember(version) { mutableStateOf(store.appsMode) }
    var opening by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    OnResume { tick++ }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val ready = shizuku is ShizukuStatus.Ready
    val home = remember(tick) { context.packageManager.resolveActivity(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName }
    val candidates = inventory.inventory?.apps.orEmpty()
        .filter { it.installedForUser && it.packageName != context.packageName && it.packageName != home && it.packageName != "moe.shizuku.privileged.api" }
        .filter { it.packageName in store.lockedApps || context.packageManager.getLaunchIntentForPackage(it.packageName) != null }
        .sortedWith(compareBy({ it.packageName !in store.lockedApps }, { it.label.lowercase() }))

    BlindiCard {
        CardHeader(
            "App Lock", "Locked apps cannot start or run in the background until you unlock them here. They lock again when the screen turns off.",
            "${store.lockedApps.size} locked", if (store.lockedApps.isEmpty()) BlindiColors.TextSecondary else BlindiColors.Success,
        )
        if (!ready) {
            Note("App Lock needs Shizuku to pause apps.", Modifier.padding(top = 4.dp), color = BlindiColors.Warning)
            TextButton(onClick = onSetUpShizuku) { Text("Set up Shizuku") }
        }
        if (!store.hasPin) Note("Set a PIN first: it is the same PIN that locks BLIND-I.", Modifier.padding(top = 4.dp), color = BlindiColors.Warning)
    }
    if (!store.hasPin) {
        BlindiLockPanel()
        return
    }
    if (store.lockedApps.isNotEmpty()) {
        BlindiCard {
            CardHeader("Open a locked app", "Unlock with ${store.appsMode.label.lowercase()}.")
            store.lockedApps.mapNotNull { pkg -> inventory.inventory?.apps?.firstOrNull { it.packageName == pkg } }.forEach { app ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(onClick = { opening = app.packageName }, enabled = ready) { Text("Open") }
                }
            }
        }
    }
    BlindiCard {
        CardHeader("Choose apps", "Tick the apps to lock.")
        if (inventory.scanning && candidates.isEmpty()) Note("Loading apps…")
        candidates.forEach { app ->
            Row(
                Modifier.fillMaxWidth().clickable(enabled = ready) {
                    selected = if (app.packageName in selected) selected - app.packageName else selected + app.packageName
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = app.packageName in selected, onCheckedChange = null, enabled = ready)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(app.label, style = MaterialTheme.typography.titleSmall)
                    Note(app.packageName)
                }
            }
        }
        Text("Unlock with", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
        ModeChoice(mode) { mode = it }
        PrimaryButton(if (busy) "Saving…" else "Save App Lock", {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            vm.saveLocked(selected, mode)
        }, Modifier.padding(top = 8.dp), enabled = ready && !busy)
        Note(
            "A locked app shows a greyed-out icon; Android says it is paused. Open it from here. " +
                "If the phone restarts while an app is unlocked, start Shizuku and open BLIND-I to lock it again.",
            Modifier.padding(top = 8.dp),
        )
    }
    message?.let { Note(it, color = BlindiColors.Warning) }

    opening?.let { pkg ->
        val label = inventory.inventory?.apps?.firstOrNull { it.packageName == pkg }?.label ?: pkg
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { opening = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            UnlockScreen(
                "Unlock $label", "Enter your PIN" + if (store.appsMode == LockMode.PIN_OR_BIOMETRIC) " or use your fingerprint." else ".",
                store.appsMode == LockMode.PIN_OR_BIOMETRIC, store,
                onUnlocked = { opening = null; vm.open(pkg) },
                onCancel = { opening = null },
            )
        }
    }
}

/** Device admin, only to stop BLIND-I from being uninstalled. */
@Composable
fun DeviceAdminPanel() {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    OnResume { tick++ }
    val active = tick >= 0 && BlindiDeviceAdmin.isActive(context)
    BlindiCard {
        CardHeader(
            "Protect BLIND-I from removal",
            "Makes BLIND-I a device admin, so Android refuses to uninstall it. BLIND-I asks for no admin powers: it cannot lock, wipe or monitor the phone.",
            if (active) "Protected" else "Off", if (active) BlindiColors.Success else BlindiColors.Warning,
        )
        if (active) {
            Note("To uninstall BLIND-I later, turn this off first (here, or Android Settings → Security → Device admin apps).", Modifier.padding(top = 4.dp))
            TextButton(onClick = { BlindiDeviceAdmin.deactivate(context); tick++ }) { Text("Turn off protection") }
        } else {
            PrimaryButton("Activate protection", { context.tryStart(BlindiDeviceAdmin.activationIntent(context)) }, Modifier.padding(top = 8.dp).testTag("activate_admin"))
            Note("Anyone holding the unlocked phone can still turn device admin off in Android settings. Lock BLIND-I and your screen too.", Modifier.padding(top = 8.dp))
        }
    }
    Spacer(Modifier.height(4.dp))
}
