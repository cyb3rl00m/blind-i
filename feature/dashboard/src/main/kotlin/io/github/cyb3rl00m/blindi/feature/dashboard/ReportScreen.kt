package io.github.cyb3rl00m.blindi.feature.dashboard

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.apps.PrivacyReport
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.VerificationTag
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.MonoLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

@Composable
fun ReportRoute(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: DashboardViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saveResult by remember { mutableStateOf<String?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = PrivacyReport.markdown(
            state.device.audit, state.apps.inventory,
            LocalDateTime.now().withNano(0).toString().replace('T', ' '),
        )
        scope.launch {
            saveResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                        ?: error("no stream")
                }.fold({ "Report saved." }, { "Could not save the report." })
            }
        }
    }

    val score = state.score
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            SubScreenHeader(
                "Privacy report",
                onBack,
                "Score ${score.value?.let { "$it / 100" } ?: "not available"} · ${score.earned} of ${score.max} points counted",
            )
        }
        item { SectionLabel("How the score is calculated") }
        items(score.components, key = { it.id }) { c ->
            Column {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(
                        if (c.included) "${c.earned} / ${c.max}" else "NOT COUNTED",
                        style = MonoLabel,
                        color = if (c.included) BlindiColors.TextPrimary else BlindiColors.TextSecondary,
                    )
                    Spacer(Modifier.width(8.dp))
                    VerificationTag(c.verification)
                }
                Note(c.explanation, Modifier.padding(top = 4.dp, bottom = 14.dp))
                BlindiDivider()
            }
        }
        item {
            Column(Modifier.padding(top = 16.dp)) {
                Note(
                    "Only checks with a known result are counted. VERIFIED values come from Android APIs, DETECTED values " +
                        "from installed packages, INFERRED values from BLIND-I's rules. A high score is not a guarantee of privacy.",
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = { save.launch("blindi-report.md") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save report as Markdown")
                }
                saveResult?.let { Note(it, Modifier.padding(top = 8.dp)) }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
