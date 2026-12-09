package io.github.cyb3rl00m.blindi.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel

/** Flat bordered surface used for grouped content. Animates its size when its content changes. */
@Composable
fun BlindiCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border by animateColorAsState(if (selected) BlindiColors.TextPrimary else BlindiColors.Border, label = "cardBorder")
    val click = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(BlindiColors.Surface, MaterialTheme.shapes.large)
            .border(1.dp, border, MaterialTheme.shapes.large)
            .then(click)
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .padding(16.dp),
        content = content,
    )
}

/** Card header with a title, an optional status pill and an optional subtitle. */
@Composable
fun CardHeader(title: String, subtitle: String? = null, status: String? = null, statusColor: Color = BlindiColors.TextSecondary) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (status != null) StatusPill(status, statusColor)
    }
    if (subtitle != null) Note(subtitle, Modifier.padding(top = 4.dp))
}

@Composable
fun StatusPill(text: String, color: Color = BlindiColors.TextSecondary) {
    Row(
        Modifier.border(1.dp, BlindiColors.Border, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text.uppercase(), style = MonoLabel, color = BlindiColors.TextPrimary)
    }
}

/** Primary action: white button with black text, as in the brand guide. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.buttonColors(
            containerColor = BlindiColors.TextPrimary,
            contentColor = BlindiColors.Background,
            disabledContainerColor = BlindiColors.SurfaceElevated,
            disabledContentColor = BlindiColors.TextSecondary,
        ),
    ) { Text(text, style = MaterialTheme.typography.titleSmall) }
}

/** Numbered step in a guide. */
@Composable
fun StepRow(number: Int, title: String, detail: String, done: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(26.dp).border(1.dp, if (done) BlindiColors.Success else BlindiColors.Border, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(if (done) "✓" else "$number", style = MonoLabel, color = if (done) BlindiColors.Success else BlindiColors.TextPrimary) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Note(detail)
        }
    }
}
