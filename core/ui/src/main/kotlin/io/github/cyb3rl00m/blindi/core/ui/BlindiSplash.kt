package io.github.cyb3rl00m.blindi.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Draws the BLIND-I mark: an eye whose lids are [open] (0 closed .. 1 open) and a diagonal
 * slash drawn up to [slash] (0 .. 1), with a black gap on each side like the logo.
 */
fun DrawScope.drawBlindiMark(open: Float, slash: Float, color: Color = Color.White, background: Color = Color.Black) {
    val w = size.minDimension
    val cx = size.width / 2
    val cy = size.height / 2
    val half = w * 0.42f
    val lid = w * 0.36f * open
    val stroke = w * 0.05f

    val eye = Path().apply {
        moveTo(cx - half, cy)
        cubicTo(cx - half * 0.45f, cy - lid, cx + half * 0.45f, cy - lid, cx + half, cy)
        cubicTo(cx + half * 0.45f, cy + lid, cx - half * 0.45f, cy + lid, cx - half, cy)
        close()
    }
    drawPath(eye, color, style = Stroke(width = stroke))

    // The iris sits behind the lids: it grows with the opening and disappears when the eye closes.
    val irisRadius = w * 0.15f * open.coerceIn(0f, 1f)
    if (irisRadius > stroke) drawCircle(color, irisRadius, Offset(cx, cy), style = Stroke(width = stroke))

    if (slash > 0f) {
        val start = Offset(cx + w * 0.38f, cy - w * 0.38f)
        val end = Offset(cx - w * 0.38f, cy + w * 0.38f)
        val tip = Offset(start.x + (end.x - start.x) * slash, start.y + (end.y - start.y) * slash)
        drawLine(background, start, tip, strokeWidth = stroke * 2.6f, cap = StrokeCap.Butt)
        drawLine(color, start, tip, strokeWidth = stroke, cap = StrokeCap.Butt)
    }
}

/**
 * Launch animation: the eye opens, the slash strikes through it, the eye shuts, and the app fades in.
 * Tap to skip.
 */
@Composable
fun BlindiSplash(onFinished: () -> Unit) {
    val open = remember { Animatable(0f) }
    val slash = remember { Animatable(0f) }
    val alpha = remember { Animatable(1f) }
    val scale = remember { Animatable(0.92f) }

    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, tween(1500, easing = FastOutSlowInEasing)) }
        open.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        delay(150)
        slash.animateTo(1f, tween(320, easing = LinearOutSlowInEasing))
        delay(120)
        open.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        delay(100)
        alpha.animateTo(0f, tween(260))
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(BlindiColors.Background)
            .testTag("splash")
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onFinished),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .size(180.dp)
                .graphicsLayer {
                    this.alpha = alpha.value
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .semantics { contentDescription = "BLIND-I" },
        ) { drawBlindiMark(open.value, slash.value) }
    }
}
