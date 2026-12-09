package io.github.cyb3rl00m.blindi.feature.minimalist

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import io.github.cyb3rl00m.blindi.core.model.Vendor
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.HubRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.tryStart

/** Where greyscale lives; menus differ by manufacturer and version, so a search hint is always given. */
fun greyscalePath(vendor: Vendor): String = when (vendor) {
    Vendor.SAMSUNG -> "Settings → Accessibility → Vision enhancements → Colour filter → Greyscale"
    Vendor.GOOGLE -> "Settings → Accessibility → Color and motion → Color correction → Grayscale, or Digital Wellbeing → Bedtime mode"
    else -> "Search Settings for \"greyscale\", \"colour correction\" or \"colour inversion\""
} + ". If the path differs, search Settings for \"greyscale\"."

@Composable
fun MinimalistRoute(vendor: Vendor?, onBack: () -> Unit, onOpenAlternative: (String) -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(MinimalistLauncher.isEnabled(context)) }
    var confirm by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item { SubScreenHeader("Minimalist mode", onBack, "Fewer colours, fewer apps on screen, fewer interruptions.") }
        item {
            Column {
                SectionLabel("BLIND-I Home")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Text-only home screen", style = MaterialTheme.typography.titleSmall)
                        Note("Clock, up to ${LauncherPrefs.MAX_FAVORITES} favourite apps and a searchable list. No icons or feeds.")
                    }
                    Switch(checked = enabled, onCheckedChange = { on ->
                        if (on) {
                            confirm = true
                        } else {
                            MinimalistLauncher.setEnabled(context, false)
                            enabled = false
                        }
                    })
                }
                if (enabled) {
                    OutlinedButton(onClick = {
                        context.tryStart(Intent(Settings.ACTION_HOME_SETTINGS)) || context.tryStart(Intent(Settings.ACTION_SETTINGS))
                    }, Modifier.padding(top = 8.dp)) { Text("Choose default home app") }
                    Note("BLIND-I never sets itself as your home screen. Pick it in Android's chooser; pick your old launcher there to switch back.")
                }
                Note(
                    "Some manufacturers (notably Xiaomi/Redmi with HyperOS) limit gestures or recent-apps when a third-party home screen is used.",
                    Modifier.padding(top = 8.dp),
                )
            }
        }
        item {
            Column {
                SectionLabel("Greyscale")
                Note(greyscalePath(vendor ?: Vendor.OTHER))
                TextButton(onClick = { context.tryStart(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Open accessibility settings") }
            }
        }
        item {
            Column {
                SectionLabel("Notifications")
                Note("Allow notifications only from people and apps that need you now. Do Not Disturb can let calls from favourites through.")
                TextButton(onClick = {
                    context.tryStart(Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)) || context.tryStart(Intent(Settings.ACTION_SETTINGS))
                }) { Text("Open Do Not Disturb") }
                Note("Per-app notification settings are on each app's page in BLIND-I → Apps → Open in Android settings.")
            }
        }
        item {
            Column {
                SectionLabel("Distraction-free checklist")
                listOf(
                    "Remove social and video apps from the home screen; open them by search instead.",
                    "Turn off notification dots (Settings → Notifications) and lock-screen notification content.",
                    "Use app timers in Digital Wellbeing (Samsung: Digital Wellbeing and parental controls).",
                    "Disable preinstalled apps you never open in the De-Google center.",
                ).forEach { Note("• $it", Modifier.padding(vertical = 4.dp)) }
            }
        }
        item {
            Column {
                SectionLabel("Open-source options")
                HubRow("Olauncher", "Another minimal text launcher", { onOpenAlternative("app.olauncher") })
                HubRow("Arcticons", "Monochrome line icon pack for launchers that support icon packs", { onOpenAlternative("com.donnnno.arcticons") })
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (confirm) {
        ConfirmDialog(
            title = "Make BLIND-I Home available?",
            sections = listOf(
                ConfirmSection("What happens", "BLIND-I Home appears as an option in Android's home-app chooser. Your current home screen stays the default until you choose otherwise."),
                ConfirmSection("How to undo", "Turn this switch off, or choose another home app in Android settings → Default apps."),
            ),
            confirmLabel = "Turn on",
            onConfirm = {
                confirm = false
                MinimalistLauncher.setEnabled(context, true)
                enabled = MinimalistLauncher.isEnabled(context)
            },
            onDismiss = { confirm = false },
        )
    }
}
