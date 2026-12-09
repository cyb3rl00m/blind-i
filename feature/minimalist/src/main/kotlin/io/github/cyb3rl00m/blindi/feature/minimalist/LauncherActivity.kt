package io.github.cyb3rl00m.blindi.feature.minimalist

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.openAppDetails
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiTheme
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Text-only home screen: clock, a few favourites, and a searchable app list. No icons, no feeds. */
class LauncherActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContent { BlindiTheme { LauncherScreen() } }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherScreen() {
    val context = LocalContext.current
    val prefs = remember { LauncherPrefs(context) }
    var apps by remember { mutableStateOf(MinimalistLauncher.launchableApps(context)) }
    var favorites by remember { mutableStateOf(prefs.favorites) }
    var hidden by remember { mutableStateOf(prefs.hidden) }
    var drawer by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(20_000)
        }
    }
    LaunchedEffect(drawer) { if (drawer) apps = MinimalistLauncher.launchableApps(context) }
    BackHandler(enabled = drawer) { drawer = false; query = "" }

    @Composable
    fun AppEntry(app: LaunchableApp, big: Boolean) {
        var menu by remember { mutableStateOf(false) }
        Box {
            Text(
                app.label,
                style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                color = BlindiColors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = { MinimalistLauncher.launch(context, app) }, onLongClick = { menu = true })
                    .padding(vertical = if (big) 10.dp else 8.dp),
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(if (app.key in favorites) "Remove from home" else "Add to home") },
                    onClick = {
                        favorites = LauncherLists.toggleFavorite(favorites, app.key).also { prefs.favorites = it }
                        menu = false
                    },
                )
                DropdownMenuItem(
                    text = { Text(if (app.key in hidden) "Show in list" else "Hide from list") },
                    onClick = {
                        hidden = (if (app.key in hidden) hidden - app.key else hidden + app.key).also { prefs.hidden = it }
                        menu = false
                    },
                )
                DropdownMenuItem(text = { Text("App info") }, onClick = { context.openAppDetails(app.packageName); menu = false })
            }
        }
    }

    Column(Modifier.fillMaxSize().background(BlindiColors.Background).safeDrawingPadding().padding(horizontal = 28.dp)) {
        if (!drawer) {
            Spacer(Modifier.height(48.dp))
            Text(now.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)), fontSize = 56.sp, color = BlindiColors.TextPrimary)
            Text(now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)), color = BlindiColors.TextSecondary)
            Spacer(Modifier.height(40.dp))
            val favs = LauncherLists.favorites(apps, favorites)
            if (favs.isEmpty()) Note("Open \"All apps\" and long-press an app to add it here.")
            favs.forEach { AppEntry(it, big = true) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { drawer = true }, modifier = Modifier.padding(bottom = 24.dp)) { Text("All apps") }
        } else {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                label = { Text("Search") }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
            LazyColumn(Modifier.weight(1f)) {
                items(LauncherLists.visible(apps, hidden, query), key = { it.key }) { AppEntry(it, big = false) }
                item { Note("${hidden.size} hidden. Long-press an app for options.", Modifier.padding(vertical = 16.dp)) }
            }
        }
    }
}
