package io.github.cyb3rl00m.blindi.feature.vault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.apps.InventoryState
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.vault.PassphrasePolicy
import io.github.cyb3rl00m.blindi.core.vault.VaultSession
import java.io.ByteArrayInputStream
import io.github.cyb3rl00m.blindi.core.vault.UnlockResult
import io.github.cyb3rl00m.blindi.core.vault.VaultEntry
import io.github.cyb3rl00m.blindi.core.vault.VaultSessionHolder
import io.github.cyb3rl00m.blindi.core.vault.VaultStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface VaultUi {
    data object Loading : VaultUi
    data object NoVault : VaultUi
    data class Locked(val lockedUntil: Long) : VaultUi
    /** [hidden] maps package name to label for apps hidden from the launcher by the vault. */
    data class Unlocked(val entries: List<VaultEntry>, val hidden: Map<String, String> = emptyMap()) : VaultUi
    data object KeyLost : VaultUi
}

const val NOTE_MIME = "text/x-blindi-note"

/** The hidden-app list is an ordinary encrypted vault entry, so it shares the vault's key, lock and deletion. */
object HiddenApps {
    const val MIME = "application/x-blindi-hidden-apps"
    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ')
    fun encode(apps: Map<String, String>): ByteArray = apps.entries.joinToString("\n") { "${clean(it.key)}\t${clean(it.value)}" }.toByteArray()
    fun decode(bytes: ByteArray): Map<String, String> =
        bytes.decodeToString().lineSequence().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
}

@HiltViewModel
class VaultViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val store: VaultStore,
    private val holder: VaultSessionHolder,
    private val gateway: PrivilegedGateway,
    private val apps: AppInventoryRepository,
) : ViewModel() {

    val shizuku: StateFlow<ShizukuStatus> = gateway.status
    val inventory: StateFlow<InventoryState> = apps.state

    private val _ui = MutableStateFlow<VaultUi>(VaultUi.Loading)
    val ui: StateFlow<VaultUi> = _ui.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Imported files whose originals the user may want to delete. */
    private val _imported = MutableStateFlow<List<Uri>>(emptyList())
    val imported: StateFlow<List<Uri>> = _imported.asStateFlow()

    @Volatile private var keyLost = false

    init {
        refresh()
    }

    private fun refresh() {
        val session = holder.session.value
        _ui.value = when {
            !store.exists() -> VaultUi.NoVault.also { keyLost = false }
            keyLost -> VaultUi.KeyLost
            session != null && session.isOpen -> {
                val entries = runCatching { session.entries() }.getOrDefault(emptyList())
                val hidden = entries.firstOrNull { it.mimeType == HiddenApps.MIME }
                    ?.let { e -> runCatching { HiddenApps.decode(session.readBytes(e)) }.getOrNull() }.orEmpty()
                VaultUi.Unlocked(entries.filterNot { it.mimeType == HiddenApps.MIME }, hidden)
            }
            else -> VaultUi.Locked(store.lockedUntil())
        }
    }

    private fun work(block: suspend () -> String?) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _message.value = try {
                withContext(Dispatchers.Default) { block() }
            } catch (e: Exception) {
                "Failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                _busy.value = false
                refresh()
            }
        }
    }

    fun create(passphrase: String, confirm: String) {
        PassphrasePolicy.problem(passphrase, confirm)?.let { _message.value = it; return }
        work {
            holder.set(store.create(passphrase.toCharArray()))
            "Vault created."
        }
    }

    fun unlock(passphrase: String) = work {
        when (val r = store.unlock(passphrase.toCharArray())) {
            is UnlockResult.Success -> { holder.set(r.session); null }
            is UnlockResult.WrongPassphrase -> "Wrong passphrase (${r.failures} failed attempt${if (r.failures == 1) "" else "s"})."
            is UnlockResult.LockedOut -> "Too many attempts. Try again later."
            UnlockResult.KeyLost -> { keyLost = true; "The device key for this vault no longer exists." }
        }
    }

    fun lock() {
        holder.lock()
        _imported.value = emptyList()
        refresh()
    }

    fun import(uris: List<Uri>) = work {
        val session = holder.session.value ?: return@work "Vault is locked."
        val resolver = context.contentResolver
        var count = 0
        uris.forEach { uri ->
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: uri.lastPathSegment ?: "file"
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            resolver.openInputStream(uri)?.use { session.import(name, mime, it, System.currentTimeMillis()) } ?: error("Could not open $name")
            count++
        }
        _imported.value = uris
        "Added $count file${if (count == 1) "" else "s"}. The originals are still in their old location."
    }

    fun deleteOriginals() = work {
        val results = _imported.value.map { uri -> runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false) }
        _imported.value = emptyList()
        val deleted = results.count { it }
        if (deleted == results.size) "Deleted $deleted original${if (deleted == 1) "" else "s"}."
        else "Deleted $deleted of ${results.size}. The app that holds the others does not allow deleting from here; remove them in your file manager."
    }

    fun dismissOriginals() {
        _imported.value = emptyList()
    }

    fun export(entry: VaultEntry, uri: Uri) = work {
        val session = holder.session.value ?: return@work "Vault is locked."
        context.contentResolver.openOutputStream(uri)?.use { session.export(entry, it) } ?: error("Could not open destination")
        "Exported ${entry.name}. The exported copy is not encrypted."
    }

    suspend fun preview(entry: VaultEntry): Bitmap? = withContext(Dispatchers.Default) {
        val session = holder.session.value ?: return@withContext null
        runCatching { session.readBytes(entry).let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size).also { bytes.fill(0) } } }.getOrNull()
    }

    fun delete(entry: VaultEntry) = work {
        holder.session.value?.delete(entry)
        "Deleted ${entry.name} from the vault."
    }

    fun changePassphrase(passphrase: String, confirm: String) {
        PassphrasePolicy.problem(passphrase, confirm)?.let { _message.value = it; return }
        work {
            val session = holder.session.value ?: return@work "Vault is locked."
            store.changePassphrase(session, passphrase.toCharArray())
            "Passphrase changed."
        }
    }

    fun destroy() = work {
        holder.lock()
        store.destroy()
        "Vault deleted."
    }

    /** Saves a note; editing replaces the old encrypted entry. */
    fun saveNote(title: String, text: String, replacing: VaultEntry?) = work {
        val session = holder.session.value ?: return@work "Vault is locked."
        val name = title.trim().ifEmpty { "Note" }
        session.import(name, NOTE_MIME, ByteArrayInputStream(text.toByteArray()), System.currentTimeMillis())
        replacing?.let(session::delete)
        "Saved $name."
    }

    suspend fun readNote(entry: VaultEntry): String? = withContext(Dispatchers.Default) {
        runCatching { holder.session.value?.readBytes(entry)?.decodeToString() }.getOrNull()
    }

    fun loadApps() {
        if (inventory.value.inventory == null && !inventory.value.scanning) viewModelScope.launch { apps.refresh() }
    }

    private fun writeHidden(session: VaultSession, hidden: Map<String, String>) {
        val old = session.entries().filter { it.mimeType == HiddenApps.MIME }
        session.import("Hidden apps", HiddenApps.MIME, ByteArrayInputStream(HiddenApps.encode(hidden)), System.currentTimeMillis())
        old.forEach(session::delete)
    }

    /**
     * Disables the app for this user, which removes it from the launcher. Not recorded in the change history,
     * because the history is not encrypted and would reveal what was hidden.
     */
    fun hide(packageName: String, label: String) = work {
        val session = holder.session.value ?: return@work "Vault is locked."
        val current = (ui.value as? VaultUi.Unlocked)?.hidden.orEmpty()
        val result = gateway.disable(packageName)
        if (!result.success) return@work "Could not hide $label: ${result.output}"
        writeHidden(session, current + (packageName to label))
        apps.refresh()
        "$label is hidden. Its data stays on the phone; unhide it here."
    }

    fun unhide(packageName: String) = work {
        val session = holder.session.value ?: return@work "Vault is locked."
        val current = (ui.value as? VaultUi.Unlocked)?.hidden.orEmpty()
        val result = gateway.enable(packageName)
        if (!result.success) return@work "Could not unhide: ${result.output}"
        writeHidden(session, current - packageName)
        apps.refresh()
        "${current[packageName] ?: packageName} is back in the launcher."
    }

    override fun onCleared() {
        holder.lock()
    }
}
