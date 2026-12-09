package io.github.cyb3rl00m.blindi.core.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.cyb3rl00m.blindi.core.model.Assessment
import io.github.cyb3rl00m.blindi.core.model.Finding
import io.github.cyb3rl00m.blindi.core.model.FindingAction
import io.github.cyb3rl00m.blindi.core.model.Verification
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel

@Composable
fun BlindiMark(modifier: Modifier = Modifier, height: Dp = 24.dp) {
    Image(
        painter = painterResource(R.drawable.blindi_mark),
        contentDescription = null,
        modifier = modifier.height(height).width(height * (855f / 639f)),
    )
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = BlindiColors.TextSecondary)
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MonoLabel,
        color = BlindiColors.TextSecondary,
        modifier = modifier.padding(top = 28.dp, bottom = 8.dp),
    )
}

@Composable
fun BlindiDivider() = HorizontalDivider(thickness = 1.dp, color = BlindiColors.Border)

fun Assessment.color(): Color = when (this) {
    Assessment.GOOD -> BlindiColors.Success
    Assessment.WARNING -> BlindiColors.Warning
    Assessment.CRITICAL -> BlindiColors.Critical
    Assessment.INFO -> BlindiColors.TextSecondary
}

fun Assessment.label(): String = when (this) {
    Assessment.GOOD -> "OK"
    Assessment.WARNING -> "Warning"
    Assessment.CRITICAL -> "Critical"
    Assessment.INFO -> "Info"
}

/** Square outlined tag saying how a fact is known. Text, not colour, carries the meaning. */
@Composable
fun VerificationTag(verification: Verification, modifier: Modifier = Modifier) {
    Text(
        verification.name,
        style = MonoLabel,
        color = BlindiColors.TextSecondary,
        modifier = modifier
            .border(1.dp, BlindiColors.Border, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun AssessmentDot(assessment: Assessment) {
    Box(
        Modifier
            .size(8.dp)
            .background(assessment.color(), CircleShape)
            .semantics { contentDescription = assessment.label() },
    )
}

/**
 * One finding. Collapsed it shows title and value; expanded it adds the explanation
 * and, if available, a button that opens the matching system settings screen.
 */
@Composable
fun FindingRow(
    finding: Finding,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onToggle: (() -> Unit)? = null,
    onAction: ((FindingAction) -> Unit)? = null,
) {
    val clickable = if (onToggle != null) Modifier.clickable(onClick = onToggle) else Modifier
    Column(modifier.fillMaxWidth().then(clickable).padding(vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AssessmentDot(finding.assessment)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(finding.title, style = MaterialTheme.typography.titleSmall)
                Text(finding.value, style = MaterialTheme.typography.bodySmall, color = BlindiColors.TextSecondary)
            }
            Spacer(Modifier.width(8.dp))
            VerificationTag(finding.verification)
        }
        if (expanded) {
            Text(
                finding.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = BlindiColors.TextSecondary,
                modifier = Modifier.padding(start = 22.dp, top = 8.dp),
            )
            val action = finding.action
            if (action != null && onAction != null) {
                TextButton(onClick = { onAction(action) }, modifier = Modifier.padding(start = 10.dp)) {
                    Text(action.label())
                }
            }
        }
    }
}

fun FindingAction.label(): String = when (this) {
    FindingAction.SECURITY_SETTINGS -> "Open security settings"
    FindingAction.DEVELOPER_SETTINGS -> "Open developer options"
    FindingAction.NETWORK_SETTINGS -> "Open network settings"
}

/** Opens the system screen for a finding. Falls back to the main Settings screen if the device lacks it. */
@Composable
fun rememberFindingActionHandler(): (FindingAction) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { action ->
            val target = when (action) {
                FindingAction.SECURITY_SETTINGS -> Settings.ACTION_SECURITY_SETTINGS
                FindingAction.DEVELOPER_SETTINGS -> Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
                // Android has no public intent for the Private DNS screen; it lives under network settings.
                FindingAction.NETWORK_SETTINGS -> Settings.ACTION_WIRELESS_SETTINGS
            }
            try {
                context.startActivity(Intent(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}

/** Labelled value row for static facts. */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier, mono: Boolean = false) {
    Column(modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(
            value,
            style = if (mono) MonoLabel else MaterialTheme.typography.bodySmall,
            color = BlindiColors.TextSecondary,
        )
    }
}
