package io.github.cyb3rl00m.blindi.feature.vault

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.ConfirmDialog
import io.github.cyb3rl00m.blindi.core.ui.ConfirmSection
import io.github.cyb3rl00m.blindi.core.ui.InfoRow
import io.github.cyb3rl00m.blindi.core.ui.Note
import io.github.cyb3rl00m.blindi.core.ui.PrimaryButton
import io.github.cyb3rl00m.blindi.core.ui.ScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.SectionLabel
import io.github.cyb3rl00m.blindi.core.ui.SegmentedTabs
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.ui.SubScreenHeader
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.core.vault.VaultEntry
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Long.readableSize(): String = when {
    this < 1024 -> "$this B"
    this < 1024 * 1024 -> "${this / 1024} KB"
    else -> "%.1f MB".format(this / 1024.0 / 1024.0)
}

@Composable
private fun PassphraseField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

@Composable
fun VaultRoute(onBack: (() -> Unit)?) {
    val viewModel: VaultViewModel = hiltViewModel()
    val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
    val inventory by viewModel.inventory.collectAsStateWithLifecycle()
    var segment by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<NoteDraft?>(null) }
    LaunchedEffect(segment) { if (segment == 3) viewModel.loadApps() }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val imported by viewModel.imported.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // No screenshots or recent-apps previews while any vault screen is visible.
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            viewModel.lock()
        }
    }
    // Lock as soon as BLIND-I leaves the screen, except while the system file picker BLIND-I opened is showing.
    val owner = LocalLifecycleOwner.current
    val awaitingPicker = remember { booleanArrayOf(false) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP && !awaitingPicker[0]) viewModel.lock() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var exportTarget by remember { mutableStateOf<VaultEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<VaultEntry?>(null) }
    var preview by remember { mutableStateOf<Pair<VaultEntry, Bitmap?>?>(null) }
    var destroyText by remember { mutableStateOf<String?>(null) }
    var changing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        awaitingPicker[0] = false
        if (uris.isNotEmpty()) viewModel.import(uris)
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        awaitingPicker[0] = false
        val entry = exportTarget
        exportTarget = null
        if (uri != null && entry != null) viewModel.export(entry, uri)
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            val intro = "Files, photos, notes and hidden apps, encrypted on this phone with AES-256-GCM. " +
                "Screenshots are blocked here, and the vault locks when you leave."
            if (onBack != null) SubScreenHeader("Encrypted vault", onBack, intro) else ScreenHeader("Vault", intro)
        }
        item {
            Column {
                message?.let { Note(it, Modifier.padding(top = 8.dp), color = BlindiColors.Warning) }
                if (busy) Note("Working… deriving keys can take a few seconds.")
            }
        }
        when (val state = ui) {
            VaultUi.Loading -> item { Note("Loading…") }
            VaultUi.NoVault -> item {
                Column {
                    SectionLabel("Create a vault")
                    Note(
                        "Choose a passphrase of several words. There is no recovery: if you forget it, or the phone is reset, " +
                            "the files in the vault cannot be decrypted by anyone, including you.",
                    )
                    PassphraseField(pass, { pass = it }, "Passphrase")
                    PassphraseField(confirm, { confirm = it }, "Repeat passphrase")
                    OutlinedButton(
                        onClick = { viewModel.create(pass, confirm); pass = ""; confirm = "" },
                        enabled = !busy, modifier = Modifier.padding(top = 12.dp),
                    ) { Text("Create vault") }
                }
            }
            is VaultUi.Locked -> item {
                Column {
                    SectionLabel("Locked")
                    val now = System.currentTimeMillis()
                    if (state.lockedUntil > now) {
                        Note("Too many wrong attempts. Try again after ${DateFormat.getTimeInstance().format(Date(state.lockedUntil))}.", color = BlindiColors.Critical)
                    }
                    PassphraseField(pass, { pass = it }, "Passphrase")
                    OutlinedButton(
                        onClick = { viewModel.unlock(pass); pass = "" },
                        enabled = !busy && state.lockedUntil <= now, modifier = Modifier.padding(top = 12.dp),
                    ) { Text("Unlock") }
                }
            }
            VaultUi.KeyLost -> item {
                Column {
                    SectionLabel("Vault cannot be opened")
                    Note(
                        "The hardware key that protects this vault was removed, for example by a device reset or a change to the screen lock " +
                            "on some phones. The encrypted files cannot be recovered.",
                    )
                    OutlinedButton(onClick = { destroyText = "" }) { Text("Delete vault data") }
                }
            }
            is VaultUi.Unlocked -> {
                item {
                    Column(Modifier.padding(top = 12.dp)) {
                        SegmentedTabs(listOf("Files", "Photos", "Notes", "Hidden apps"), segment, { segment = it })
                    }
                }
                val photos = state.entries.filter { it.mimeType.startsWith("image/") || it.mimeType.startsWith("video/") }
                val notes = state.entries.filter { it.mimeType == NOTE_MIME }
                val files = state.entries - photos.toSet() - notes.toSet()
                when (segment) {
                    0, 1 -> {
                        val shown = if (segment == 0) files else photos
                        item(key = "add_$segment") {
                            Row(Modifier.animateItem().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton(if (segment == 0) "Add files" else "Add photos", onClick = {
                                    awaitingPicker[0] = true
                                    picker.launch(if (segment == 0) arrayOf("*/*") else arrayOf("image/*", "video/*"))
                                }, enabled = !busy)
                                OutlinedButton(onClick = viewModel::lock) { Text("Lock") }
                            }
                        }
                        item(key = "label_$segment") { SectionLabel("${if (segment == 0) "Files" else "Photos"} · ${shown.size}", Modifier.animateItem()) }
                        if (shown.isEmpty()) item(key = "empty_$segment") { Note("Nothing here yet.", Modifier.animateItem()) }
                        items(shown, key = { it.id }) { entry ->
                            Column(Modifier.animateItem()) {
                                InfoRow(entry.name, "${entry.size.readableSize()} · ${entry.mimeType} · added ${DateFormat.getDateInstance().format(Date(entry.addedAt))}")
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (entry.mimeType.startsWith("image/")) {
                                        TextButton(onClick = { scope.launch { preview = entry to viewModel.preview(entry) } }) { Text("View") }
                                    }
                                    TextButton(onClick = { exportTarget = entry; awaitingPicker[0] = true; exporter.launch(entry.name) }) { Text("Export") }
                                    TextButton(onClick = { deleteTarget = entry }) { Text("Delete") }
                                }
                                BlindiDivider()
                            }
                        }
                    }
                    2 -> {
                        item(key = "add_note") {
                            Row(Modifier.animateItem().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton("New note", onClick = { editing = NoteDraft(null, "", "") }, enabled = !busy)
                                OutlinedButton(onClick = viewModel::lock) { Text("Lock") }
                            }
                        }
                        item(key = "label_notes") { SectionLabel("Notes · ${notes.size}", Modifier.animateItem()) }
                        if (notes.isEmpty()) item(key = "empty_notes") { Note("Notes are written and stored encrypted; they never touch the clipboard or a file.", Modifier.animateItem()) }
                        items(notes, key = { it.id }) { entry ->
                            Column(Modifier.animateItem()) {
                                InfoRow(entry.name, "Edited ${DateFormat.getDateTimeInstance().format(Date(entry.addedAt))}")
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { scope.launch { viewModel.readNote(entry)?.let { editing = NoteDraft(entry, entry.name, it) } } }) { Text("Open") }
                                    TextButton(onClick = { deleteTarget = entry }) { Text("Delete") }
                                }
                                BlindiDivider()
                            }
                        }
                    }
                    else -> {
                        item(key = "hidden_intro") {
                            Column(Modifier.animateItem()) {
                                Note(
                                    "Hidden apps are turned off for your user, so they leave the home screen and app drawer and cannot run. " +
                                        "Their data stays. The list of hidden apps is stored encrypted in the vault.",
                                    Modifier.padding(top = 8.dp),
                                )
                                if (shizuku !is ShizukuStatus.Ready) {
                                    Note("Hiding apps needs Shizuku. Start it from the Apps tab, then come back.", color = BlindiColors.Warning)
                                }
                            }
                        }
                        item(key = "label_hidden") { SectionLabel("Hidden · ${state.hidden.size}", Modifier.animateItem()) }
                        items(state.hidden.entries.toList(), key = { "hidden_" + it.key }) { (pkg, label) ->
                            Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                                InfoRow(label, pkg, Modifier.weight(1f))
                                TextButton(onClick = { viewModel.unhide(pkg) }, enabled = !busy && shizuku is ShizukuStatus.Ready) { Text("Unhide") }
                            }
                        }
                        if (shizuku is ShizukuStatus.Ready) {
                            val candidates = inventory.inventory?.apps.orEmpty()
                                .filter { !it.isSystem && it.enabled && it.installedForUser && it.packageName != context.packageName && it.packageName !in state.hidden }
                                .sortedBy { it.label.lowercase() }
                            item(key = "label_hide") { SectionLabel("Hide an app", Modifier.animateItem()) }
                            if (inventory.scanning) item(key = "scanning") { Note("Loading apps…", Modifier.animateItem()) }
                            items(candidates, key = { "cand_" + it.packageName }) { app ->
                                Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                                    InfoRow(app.label, app.packageName, Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.hide(app.packageName, app.label) }, enabled = !busy) { Text("Hide") }
                                }
                            }
                        }
                    }
                }
                item {
                    Column {
                        SectionLabel("Settings")
                        if (changing) {
                            PassphraseField(pass, { pass = it }, "New passphrase")
                            PassphraseField(confirm, { confirm = it }, "Repeat new passphrase")
                            Row {
                                TextButton(onClick = { viewModel.changePassphrase(pass, confirm); pass = ""; confirm = ""; changing = false }) { Text("Save") }
                                TextButton(onClick = { changing = false; pass = ""; confirm = "" }) { Text("Cancel") }
                            }
                        } else {
                            TextButton(onClick = { changing = true }) { Text("Change passphrase") }
                        }
                        TextButton(onClick = { destroyText = "" }) { Text("Delete vault and all its files", color = BlindiColors.Critical) }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(vertical = 24.dp)) {
                SectionLabel("What the vault does not do")
                Note("• It does not encrypt the whole phone. Android's own file-based encryption does that.")
                Note("• It cannot protect files while the vault is unlocked on a compromised phone.")
                Note("• Deleting files or the vault removes the keys, but flash memory may keep old blocks until they are reused.")
                Note("• A duress passphrase is not available yet: it needs a separate security review. A system-wide duress PIN that wipes the phone is not possible for Android apps.")
                Note("• There is no cloud backup. Export files you cannot afford to lose; exported copies are not encrypted.")
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (imported.isNotEmpty()) {
        ConfirmDialog(
            title = "Delete the originals?",
            sections = listOf(
                ConfirmSection("Files", "${imported.size} file${if (imported.size == 1) "" else "s"} now encrypted in the vault."),
                ConfirmSection("Why", "The unencrypted originals are still in their old folder until you delete them."),
                ConfirmSection("Note", "Deleting them cannot be undone. Some apps do not allow deleting from here; BLIND-I will tell you."),
            ),
            confirmLabel = "Delete originals",
            onConfirm = viewModel::deleteOriginals,
            onDismiss = viewModel::dismissOriginals,
        )
    }
    editing?.let { draft ->
        NoteEditor(
            draft,
            onSave = { title, text -> editing = null; viewModel.saveNote(title, text, draft.entry) },
            onDismiss = { editing = null },
        )
    }
    deleteTarget?.let { entry ->
        ConfirmDialog(
            title = "Delete ${entry.name}?",
            sections = listOf(ConfirmSection("Effect", "The encrypted file is removed from the vault. This cannot be undone.")),
            confirmLabel = "Delete",
            onConfirm = { deleteTarget = null; viewModel.delete(entry) },
            onDismiss = { deleteTarget = null },
        )
    }
    preview?.let { (entry, bitmap) ->
        AlertDialog(
            onDismissRequest = { preview = null },
            containerColor = BlindiColors.SurfaceElevated,
            title = { Text(entry.name) },
            text = {
                if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = entry.name, modifier = Modifier.fillMaxWidth())
                else Note("This image cannot be shown.")
            },
            confirmButton = { TextButton(onClick = { preview = null }) { Text("Close") } },
        )
    }
    destroyText?.let { typed ->
        AlertDialog(
            onDismissRequest = { destroyText = null },
            containerColor = BlindiColors.SurfaceElevated,
            title = { Text("Delete the vault?") },
            text = {
                Column {
                    Note("All encrypted files and the vault key are deleted. This cannot be undone. Type DELETE to confirm.")
                    OutlinedTextField(value = typed, onValueChange = { destroyText = it }, singleLine = true, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = { destroyText = null; viewModel.destroy() }, enabled = typed == "DELETE") {
                    Text("Delete", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = { TextButton(onClick = { destroyText = null }) { Text("Cancel") } },
        )
    }
}

private data class NoteDraft(val entry: VaultEntry?, val title: String, val text: String)

@Composable
private fun NoteEditor(draft: NoteDraft, onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
    var title by remember(draft) { mutableStateOf(draft.title) }
    var text by remember(draft) { mutableStateOf(draft.text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BlindiColors.SurfaceElevated,
        title = { Text(if (draft.entry == null) "New note" else "Edit note") },
        text = {
            Column {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    text, { text = it }, label = { Text("Note") },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp).padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(title, text) }) { Text("Save encrypted") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
