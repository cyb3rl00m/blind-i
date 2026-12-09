package io.github.cyb3rl00m.blindi.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel

data class PlannedFeature(val name: String, val phase: Int, val description: String)

/**
 * Honest placeholder for a section that is not built yet: it lists what is planned and when,
 * and contains no controls that pretend to work.
 */
@Composable
fun PlannedFeatureScreen(
    title: String,
    intro: String,
    features: List<PlannedFeature>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item { ScreenHeader(title, intro) }
        item { SectionLabel("Not available yet") }
        items(features, key = { it.name }) { feature ->
            Column {
                Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(feature.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text("PHASE ${feature.phase}", style = MonoLabel, color = BlindiColors.TextSecondary)
                    }
                    Text(feature.description, style = MaterialTheme.typography.bodySmall, color = BlindiColors.TextSecondary)
                }
                BlindiDivider()
            }
        }
    }
}
