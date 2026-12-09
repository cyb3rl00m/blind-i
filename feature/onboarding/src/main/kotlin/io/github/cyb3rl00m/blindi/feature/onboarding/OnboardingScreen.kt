package io.github.cyb3rl00m.blindi.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.flows.AppPermissionsPanel
import io.github.cyb3rl00m.blindi.core.flows.BlindiLockPanel
import io.github.cyb3rl00m.blindi.core.flows.BlindiDeviceAdmin
import io.github.cyb3rl00m.blindi.core.flows.LockViewModel
import androidx.compose.ui.platform.LocalContext
import io.github.cyb3rl00m.blindi.core.flows.DeviceAdminPanel
import io.github.cyb3rl00m.blindi.core.flows.RestorePanel
import io.github.cyb3rl00m.blindi.core.flows.FDroidPanel
import io.github.cyb3rl00m.blindi.core.flows.FlowsViewModel
import io.github.cyb3rl00m.blindi.core.flows.LauncherPanel
import io.github.cyb3rl00m.blindi.core.flows.ProfilePickerPanel
import io.github.cyb3rl00m.blindi.core.flows.ReplaceAppsPanel
import io.github.cyb3rl00m.blindi.core.flows.SecureDnsPanel
import io.github.cyb3rl00m.blindi.core.flows.ShizukuSetupPanel
import io.github.cyb3rl00m.blindi.core.flows.TrackingPanel
import io.github.cyb3rl00m.blindi.core.flows.VaultSetupPanel
import io.github.cyb3rl00m.blindi.core.flows.VpnAppsPanel
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.PrimaryButton
import io.github.cyb3rl00m.blindi.core.ui.drawBlindiMark
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel

private data class Slide(val label: String, val title: String, val body: String)

private val slides = listOf(
    Slide("Welcome", "", ""),
    Slide("Shizuku", "Connect Shizuku", "Shizuku gives BLIND-I the system access it needs to remove bloat and stop tracking services, without rooting your phone."),
    Slide("Permissions", "Permissions", "What BLIND-I needs and why. Nothing you allow here sends data anywhere."),
    Slide("App stores", "Private app stores", "F-Droid for open-source apps, verified against its published key. Aurora Store for Google Play apps without a Google account."),
    Slide("Backup", "Create a restore point", "Saves what is installed and turned on now, before BLIND-I changes anything. Export it to keep a copy off the phone."),
    Slide("Apps", "Replace your apps", "Private, open-source apps from F-Droid for the apps you use. Replace installs the new app, then removes the old one. Keep any app you prefer."),
    Slide("Tracking", "Stop tracking", "Services on this phone that collect data or serve ads, including Google's. You choose what to disable."),
    Slide("DNS", "Secure DNS", "Pick a free, encrypted DNS service. Your network and internet provider can no longer see which sites you visit."),
    Slide("Profile", "Privacy profile", "How far should BLIND-I go? Every change can be undone."),
    Slide("VPN", "Private VPN", "A VPN hides your IP address from websites and your traffic from your network. These are open source and trustworthy."),
    Slide("Launcher", "Minimal home screen", "Fewer colours, fewer apps, fewer distractions. Optional."),
    Slide("Vault", "Encrypted vault", "A safe place for files, photos, notes and hidden apps."),
    Slide("Lock", "Lock BLIND-I", "Ask for a PIN or your fingerprint when BLIND-I opens. The same PIN protects App Lock."),
    Slide("Protect", "Keep BLIND-I installed", "Make BLIND-I a device admin so it cannot be uninstalled without turning this off first."),
    Slide("Done", "You're protected", ""),
)

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val vm: FlowsViewModel = hiltViewModel()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableIntStateOf(0) }
    var forward by remember { mutableIntStateOf(1) }
    val progress by animateFloatAsState(page / (slides.size - 1f), tween(450, easing = FastOutSlowInEasing), label = "progress")
    val vendor = inventory.inventory?.vendor
    fun go(to: Int) {
        forward = if (to > page) 1 else -1
        page = to.coerceIn(0, slides.lastIndex)
    }
    val toShizuku = { go(1) }
    BackHandler(enabled = page > 0) { go(page - 1) }

    Column(Modifier.fillMaxSize().background(BlindiColors.Background).safeDrawingPadding().testTag("onboarding")) {
        if (page in 1 until slides.lastIndex) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("STEP $page OF ${slides.size - 2} · ${slides[page].label.uppercase()}", style = MonoLabel, color = BlindiColors.TextSecondary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { go(slides.lastIndex) }) { Text("Skip setup") }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = BlindiColors.TextPrimary,
                    trackColor = BlindiColors.Border,
                    drawStopIndicator = {},
                )
            }
        }
        AnimatedContent(
            targetState = page,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val dir = forward
                (slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { it / 3 * dir } + fadeIn(tween(320, 80)))
                    .togetherWith(slideOutHorizontally(tween(380, easing = FastOutSlowInEasing)) { -it / 3 * dir } + fadeOut(tween(200)))
            },
            label = "slides",
        ) { index ->
            when (index) {
                0 -> WelcomeSlide { go(1) }
                slides.lastIndex -> DoneSlide(vm, onFinished)
                else -> SlidePage(slides[index]) {
                    when (index) {
                        1 -> ShizukuSetupPanel(vendor)
                        2 -> AppPermissionsPanel()
                        3 -> FDroidPanel()
                        4 -> RestorePanel()
                        5 -> ReplaceAppsPanel(onSetUpShizuku = toShizuku)
                        6 -> TrackingPanel(onSetUpShizuku = toShizuku)
                        7 -> SecureDnsPanel()
                        8 -> ProfilePickerPanel(onSetUpShizuku = toShizuku)
                        9 -> VpnAppsPanel()
                        10 -> LauncherPanel()
                        11 -> VaultSetupPanel()
                        12 -> BlindiLockPanel()
                        13 -> DeviceAdminPanel()
                    }
                }
            }
        }
        if (page in 1 until slides.lastIndex) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { go(page - 1) }) { Text("Back") }
                PrimaryButton("Continue", { go(page + 1) }, Modifier.size(width = 180.dp, height = 52.dp).testTag("onboarding_next"))
            }
        }
    }
}

@Composable
private fun SlidePage(slide: Slide, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(slide.title, style = MaterialTheme.typography.headlineMedium)
        Note(slide.body, Modifier.padding(top = 8.dp, bottom = 16.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun WelcomeSlide(onStart: () -> Unit) {
    val breathe = remember { Animatable(0.92f) }
    LaunchedEffect(Unit) {
        breathe.animateTo(1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fade.animateTo(1f, tween(700)) }
    Box(Modifier.fillMaxSize().padding(28.dp)) {
        Column(
            Modifier.align(Alignment.Center).graphicsLayer { alpha = fade.value },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(132.dp).graphicsLayer { scaleX = breathe.value; scaleY = breathe.value }) { drawBlindiMark(open = 1f, slash = 1f) }
            Spacer(Modifier.height(36.dp))
            Text("Welcome to BLIND-I", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                "Your phone. Your privacy. Your rules.", color = BlindiColors.TextSecondary,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp), letterSpacing = 1.sp,
            )
            Note(
                "In a few steps BLIND-I removes bloat and tracking, encrypts your DNS, replaces apps with private ones and sets up a vault. Nothing changes without your OK.",
                Modifier.padding(top = 24.dp),
            )
        }
        PrimaryButton("Get started", onStart, Modifier.align(Alignment.BottomCenter).testTag("get_started"))
    }
}

@Composable
private fun DoneSlide(vm: FlowsViewModel, onFinished: () -> Unit) {
    val lock: LockViewModel = hiltViewModel()
    val context = LocalContext.current
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val dns by vm.dnsStatus.collectAsStateWithLifecycle()
    val audit by vm.audit.collectAsStateWithLifecycle()
    val privateDns = audit.audit?.findings?.firstOrNull { it.id == "private_dns" }?.value?.contains('.') == true
    val items = listOf(
        "Shizuku connected" to (shizuku is ShizukuStatus.Ready),
        "F-Droid installed" to vm.installer.isInstalled(),
        "Secure DNS on" to (dns.running || privateDns),
        "Privacy profile chosen" to (vm.prefs.profile != null),
        "Vault created" to vm.vaultExists,
        "BLIND-I locked" to lock.store.blindiLockEnabled,
        "Protected from removal" to BlindiDeviceAdmin.isActive(context),
    )
    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
        Text("You're protected", style = MaterialTheme.typography.headlineMedium)
        Note("You can change everything later. Run this setup again from Settings.", Modifier.padding(top = 8.dp, bottom = 24.dp))
        items.forEachIndexed { i, (label, done) ->
            val alpha = remember { Animatable(0f) }
            LaunchedEffect(Unit) { alpha.animateTo(1f, tween(350, delayMillis = 120 * i)) }
            Row(Modifier.padding(vertical = 8.dp).graphicsLayer { this.alpha = alpha.value }, verticalAlignment = Alignment.CenterVertically) {
                Text(if (done) "✓" else "–", color = if (done) BlindiColors.Success else BlindiColors.TextSecondary, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(16.dp))
                Text(label, color = if (done) BlindiColors.TextPrimary else BlindiColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(32.dp))
        PrimaryButton("Open BLIND-I", { vm.prefs.done = true; onFinished() }, Modifier.testTag("finish_setup"))
    }
}
