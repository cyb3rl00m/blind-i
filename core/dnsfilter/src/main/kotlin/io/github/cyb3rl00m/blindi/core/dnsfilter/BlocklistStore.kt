package io.github.cyb3rl00m.blindi.core.dnsfilter

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection

data class BlocklistInfo(
    val builtin: Int,
    val imported: Int,
    val importedSource: String?,
    val allowlist: List<String>,
    val preset: DnsPreset,
    /** When false the on-device service only encrypts DNS and blocks nothing. */
    val blockTrackers: Boolean,
)

/** Blocklists and settings for DNS filtering, stored only in BLIND-I's private storage. */
@Singleton
class BlocklistStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val prefs = context.getSharedPreferences("dns_filter", Context.MODE_PRIVATE)
    private val importedFile = File(context.filesDir, "blocklist-imported.txt")
    @Volatile private var importedCache: Set<String>? = null

    private val _info = MutableStateFlow(readInfo())
    val info: StateFlow<BlocklistInfo> = _info.asStateFlow()

    private fun imported(): Set<String> = importedCache ?: (
        if (importedFile.exists()) importedFile.useLines { HostsParser.parse(it) } else emptySet()
        ).also { importedCache = it }

    private fun allowlist(): Set<String> = prefs.getStringSet(KEY_ALLOW, emptySet()).orEmpty()

    private fun readInfo() = BlocklistInfo(
        builtin = BuiltinBlocklist.domains.size,
        imported = prefs.getInt(KEY_IMPORTED_COUNT, 0),
        importedSource = prefs.getString(KEY_IMPORTED_SOURCE, null),
        allowlist = allowlist().sorted(),
        preset = DnsPresets.byId(prefs.getString(KEY_PRESET, null)),
        blockTrackers = prefs.getBoolean(KEY_BLOCK, true),
    )

    private fun publish() {
        _info.value = readInfo()
    }

    fun matcher(): DomainMatcher =
        if (prefs.getBoolean(KEY_BLOCK, true)) DomainMatcher(BuiltinBlocklist.domains + imported(), allowlist())
        else DomainMatcher(emptySet(), emptySet())

    fun setPreset(preset: DnsPreset) {
        prefs.edit().putString(KEY_PRESET, preset.id).apply()
        publish()
    }

    fun setBlockTrackers(block: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK, block).apply()
        publish()
    }

    /** Returns false if [domain] is not a valid domain name. */
    fun allow(domain: String): Boolean {
        val d = domain.trim().lowercase().removePrefix("*.")
        if (!HostsParser.isDomain(d)) return false
        prefs.edit().putStringSet(KEY_ALLOW, allowlist() + d).apply()
        publish()
        return true
    }

    fun removeAllowed(domain: String) {
        prefs.edit().putStringSet(KEY_ALLOW, allowlist() - domain).apply()
        publish()
    }

    /** Replaces the imported list. Returns the number of valid domains kept. */
    fun saveImported(domains: Set<String>, source: String): Int {
        importedFile.writeText(domains.sorted().joinToString("\n"))
        importedCache = domains
        prefs.edit().putInt(KEY_IMPORTED_COUNT, domains.size).putString(KEY_IMPORTED_SOURCE, source).apply()
        publish()
        return domains.size
    }

    fun clearImported() {
        importedFile.delete()
        importedCache = emptySet()
        prefs.edit().remove(KEY_IMPORTED_COUNT).remove(KEY_IMPORTED_SOURCE).apply()
        publish()
    }

    /**
     * Downloads a list the user asked for. HTTPS only, size-capped, and parsed line by line so
     * nothing in the file is executed or trusted beyond being a domain name.
     */
    fun download(url: String): Set<String> {
        val parsed = URL(url)
        if (parsed.protocol != "https") throw IOException("Only HTTPS lists are accepted.")
        val connection = parsed.openConnection() as HttpsURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Server answered ${connection.responseCode}.")
            if (connection.url.protocol != "https") throw IOException("Redirected away from HTTPS.")
            var read = 0L
            return connection.inputStream.bufferedReader().useLines { lines ->
                HostsParser.parse(
                    lines.onEach {
                        read += it.length + 1
                        if (read > MAX_DOWNLOAD_BYTES) throw IOException("List is larger than 40 MB.")
                    },
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val STEVENBLACK_URL = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"
        private const val MAX_DOWNLOAD_BYTES = 40L * 1024 * 1024
        private const val KEY_ALLOW = "allowlist"
        private const val KEY_PRESET = "preset"
        private const val KEY_BLOCK = "block_trackers"
        private const val KEY_IMPORTED_COUNT = "imported_count"
        private const val KEY_IMPORTED_SOURCE = "imported_source"
    }
}
