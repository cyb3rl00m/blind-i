package io.github.cyb3rl00m.blindi.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel

/** Header for screens below a tab: back button plus title. */
@Composable
fun SubScreenHeader(title: String, onBack: () -> Unit, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        TextButton(onClick = onBack, modifier = Modifier.padding(start = 0.dp)) { Text("‹ Back") }
        ScreenHeader(title, subtitle, Modifier.padding(top = 0.dp))
    }
}

/** A row that opens a sub-screen. */
@Composable
fun HubRow(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: String? = null) {
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = BlindiColors.TextSecondary)
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                Text(trailing, style = MonoLabel, color = BlindiColors.TextSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Text("›", style = MaterialTheme.typography.titleMedium, color = BlindiColors.TextSecondary)
        }
        BlindiDivider()
    }
}

/** Small outlined label. Colour is decoration only; the text carries the meaning. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color = BlindiColors.TextSecondary) {
    Text(
        text.uppercase(),
        style = MonoLabel,
        color = color,
        modifier = modifier
            .border(1.dp, BlindiColors.Border, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

fun RiskClass.color(): Color = when (this) {
    RiskClass.SAFE_CANDIDATE -> BlindiColors.Success
    RiskClass.REVIEW -> BlindiColors.Warning
    RiskClass.CRITICAL -> BlindiColors.Critical
    RiskClass.UNKNOWN, RiskClass.USER_APP -> BlindiColors.TextSecondary
}

/** Plain body text in the secondary colour. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = BlindiColors.TextSecondary) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = modifier)
}

/** Starts an activity and reports whether the device had a screen for it. */
fun Context.tryStart(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}

fun Context.openAppDetails(packageName: String) {
    if (!tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))) {
        tryStart(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS))
    }
}
