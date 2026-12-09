package io.github.cyb3rl00m.blindi.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors

/** Text tabs with an animated underline. Used instead of nested screens to keep navigation flat. */
@Composable
fun SegmentedTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            options.forEachIndexed { i, label ->
                val color by animateColorAsState(if (i == selected) BlindiColors.TextPrimary else BlindiColors.TextSecondary, tween(220), label = "tabText")
                val line by animateColorAsState(if (i == selected) BlindiColors.TextPrimary else BlindiColors.Background, tween(220), label = "tabLine")
                Column(Modifier.clickable { onSelect(i) }.testTag("segment_$i"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.padding(vertical = 12.dp))
                    Box(Modifier.height(2.dp).width(24.dp).background(line))
                }
            }
        }
        BlindiDivider()
    }
}

/** Animated container that slides between segments in the direction of travel. */
@Composable
fun SegmentContent(selected: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    AnimatedContent(
        targetState = selected,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 4 * dir } + fadeIn(tween(240)))
                .togetherWith(slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 4 * dir } + fadeOut(tween(160)))
        },
        label = "segments",
    ) { content(it) }
}
