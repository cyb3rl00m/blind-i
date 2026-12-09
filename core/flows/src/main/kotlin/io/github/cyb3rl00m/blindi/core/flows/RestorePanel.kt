package io.github.cyb3rl00m.blindi.core.flows

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.BlindiCard
import io.github.cyb3rl00m.blindi.core.ui.CardHeader
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.PrimaryButton
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.ui.tryStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class RestoreViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val points: RestorePoints,
    gateway: PrivilegedGateway,
) : ViewModel() {
    val shizuku: StateFlow<ShizukuStatus> = gateway.status
    private val _list = MutableStateFlow(points.list())
    val list: StateFlow<List<RestorePoint>> = _list.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _plan = MutableStateFlow<Pair<RestorePoint, RestorePlan>?>(null)
    val plan: StateFlow<Pair<RestorePoint, RestorePlan>?> = _plan.asStateFlow()
    /** Apps from the last previewed point that are not on this phone; stays visible after the dialog closes. */
    private val _missing = MutableStateFlow<List<PackageState>>(emptyList())
    val missing: StateFlow<List<PackageState>> = _missing.asStateFlow()

    fun hideMissing() {
        _missing.value = emptyList()
    }

    private fun work(block: suspend () -> String?) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _message.value = try { block() } catch (e: Exception) { "Failed: ${e.message ?: e.javaClass.simpleName}" }
            _list.value = points.list()
            _busy.value = false
        }
    }

    fun create() = work {
        val p = points.create("Restore point")
        "Saved: ${p.packages.count { it.installed && it.enabled }} active apps and services. Export it to keep a copy off the phone."
    }

    fun preview(point: RestorePoint) = work {
        val p = points.plan(point)
        _plan.value = point to p
        _missing.value = p.missing
        null
    }

    fun dismissPlan() {
        _plan.value = null
    }

    fun restore(plan: RestorePlan) = work {
        _plan.value = null
        points.restore(plan)
    }

    fun delete(point: RestorePoint) = work {
        points.delete(point)
        "Deleted."
    }

    fun export(point: RestorePoint, uri: Uri) = work {
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(RestoreFormat.encode(point).toByteArray()) } ?: error("Could not open the file")
        }
        "Exported. Keep it somewhere other than this phone, for example a computer or USB stick."
    }

    fun import(uri: Uri) = work {
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { String(it.readNBytesCompat(MAX_IMPORT)) }
        } ?: error("Could not open the file")
        val point = RestoreFormat.decode(text) ?: return@work "This is not a BLIND-I restore point."
        points.save(point)
        "Imported the restore point from ${DateFormat.getDateTimeInstance().format(Date(point.createdAt))}."
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < max) {
            val n = read(buf, 0, minOf(buf.size, max - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private companion object {
        const val MAX_IMPORT = 2 * 1024 * 1024
    }
}

/** Backup of what is installed and active, and the DNS setting, to undo changes or rebuild after a reset. */
@Composable
fun RestorePanel() {
    val vm: RestoreViewModel = hiltViewModel()
    val list by vm.list.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val missing by vm.missing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var exportTarget by remember { mutableStateOf<RestorePoint?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val p = exportTarget
        exportTarget = null
        if (uri != null && p != null) vm.export(p, uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.import(uri) }

    BlindiCard {
        CardHeader(
            "Restore points",
            "Saves which apps and system services are installed and turned on, and your Private DNS. " +
                "Restoring turns back on and brings back everything that was active. It never removes anything.",
            if (list.isEmpty()) "None yet" else "${list.size} saved", if (list.isEmpty()) BlindiColors.Warning else BlindiColors.Success,
        )
        PrimaryButton(if (busy) "Working…" else "Create restore point now", vm::create, Modifier.padding(top = 8.dp).testTag("create_restore_point"), enabled = !busy)
        TextButton(onClick = { importer.launch(arrayOf("text/plain", "application/octet-stream")) }) { Text("Import from a file") }
        Note(
            "Not included: your photos, chats and app data. Android does not let any app read other apps' data. " +
                "Use each app's own backup, copy photos to a computer, and export the vault.",
            Modifier.padding(top = 4.dp),
        )
    }
    list.forEach { p ->
        BlindiCard {
            CardHeader(
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(p.createdAt)),
                "${p.packages.count { it.installed && it.enabled }} active apps and services · DNS ${p.dns.removePrefix("hostname:")}",
            )
            Row {
                TextButton(onClick = { vm.preview(p) }, enabled = !busy) { Text("Restore") }
                TextButton(onClick = { exportTarget = p; exporter.launch("blindi-restore-${p.createdAt}.txt") }) { Text("Export") }
                TextButton(onClick = { vm.delete(p) }) { Text("Delete") }
            }
        }
    }
    message?.let { Note(it, color = BlindiColors.Warning) }
    if (missing.isNotEmpty()) {
        BlindiCard {
            CardHeader("Install again", "Apps from the restore point that are not on this phone. Each opens in Aurora Store, F-Droid or another store.")
            missing.take(80).forEach { m ->
                TextButton(onClick = { context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${m.pkg}"))) }) { Text(m.label) }
            }
            TextButton(onClick = vm::hideMissing) { Text("Hide list") }
        }
    }

    plan?.let { (_, pl) ->
        val ready = shizuku is ShizukuStatus.Ready
        ConfirmDialog(
            title = if (pl.isEmpty) "Nothing to restore" else "Restore this point?",
            sections = buildList {
                if (pl.isEmpty) add(ConfirmSection("Status", "Everything that was active at this point is still active."))
                if (pl.reinstall.isNotEmpty()) add(ConfirmSection("Bring back", pl.reinstall.joinToString { it.label }))
                if (pl.enable.isNotEmpty()) add(ConfirmSection("Turn on again", pl.enable.joinToString { it.label }))
                pl.dns?.let { add(ConfirmSection("Private DNS", it.removePrefix("hostname:"))) }
                if (pl.missing.isNotEmpty()) add(ConfirmSection("Install again yourself", "${pl.missing.size} apps. They are listed under Install again after this dialog."))
                if (!ready && (pl.reinstall.isNotEmpty() || pl.enable.isNotEmpty() || pl.dns != null)) {
                    add(ConfirmSection("Needs Shizuku", "Start Shizuku first; Android lets only it turn system apps back on."))
                }
            },
            confirmLabel = "Restore",
            onConfirm = { if (ready && !pl.isEmpty) vm.restore(pl) else vm.dismissPlan() },
            onDismiss = vm::dismissPlan,
        )
    }
}
