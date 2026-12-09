package io.github.cyb3rl00m.blindi.core.flows

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.database.OperationHistoryRepository
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedCommands
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class PackageState(val pkg: String, val label: String, val installed: Boolean, val enabled: Boolean)

/** [dns] is "automatic" or "hostname:<host>". */
data class RestorePoint(val createdAt: Long, val label: String, val dns: String, val packages: List<PackageState>)

/** What restoring a point would change on this phone. */
data class RestorePlan(
    /** Present but disabled now, enabled in the point. */
    val enable: List<PackageState>,
    /** Uninstalled for this user now, still on the system: brought back with install-existing. */
    val reinstall: List<PackageState>,
    /** Not on this phone at all: the user installs them again, for example from F-Droid or Aurora Store. */
    val missing: List<PackageState>,
    val dns: String?,
) {
    val isEmpty get() = enable.isEmpty() && reinstall.isEmpty() && missing.isEmpty() && dns == null
}

/** Plain-text format, so exported files are readable and imports are easy to validate. Pure code, unit-tested. */
object RestoreFormat {
    private const val HEADER = "BLIND-I restore point v1"
    private const val MAX_PACKAGES = 5_000

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').take(200)

    fun encode(p: RestorePoint): String = buildString {
        appendLine(HEADER)
        appendLine("created\t${p.createdAt}")
        appendLine("label\t${clean(p.label)}")
        appendLine("dns\t${p.dns}")
        p.packages.forEach { appendLine("pkg\t${it.pkg}\t${if (it.installed) 1 else 0}\t${if (it.enabled) 1 else 0}\t${clean(it.label)}") }
    }

    private fun validDns(d: String) = d == "automatic" || (d.startsWith("hostname:") && PrivilegedCommands.isValidHostname(d.removePrefix("hostname:")))

    /** Returns null for anything that is not a valid restore point. Imported files are untrusted. */
    fun decode(text: String): RestorePoint? {
        val lines = text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotEmpty() }.toList()
        if (lines.firstOrNull() != HEADER) return null
        var created = 0L
        var label = ""
        var dns = "automatic"
        val packages = mutableListOf<PackageState>()
        for (line in lines.drop(1)) {
            val f = line.split('\t')
            when (f[0]) {
                "created" -> created = f.getOrNull(1)?.toLongOrNull() ?: return null
                "label" -> label = f.getOrNull(1).orEmpty().take(200)
                "dns" -> dns = f.getOrNull(1)?.takeIf(::validDns) ?: return null
                "pkg" -> {
                    if (f.size < 4 || !PrivilegedCommands.isValidPackage(f[1]) || packages.size >= MAX_PACKAGES) return null
                    packages += PackageState(f[1], f.getOrNull(4)?.take(200) ?: f[1], f[2] == "1", f[3] == "1")
                }
            }
        }
        return if (created > 0 && packages.isNotEmpty()) RestorePoint(created, label, dns, packages) else null
    }

    /** Brings back what was active at the point. It never disables or removes anything. */
    fun plan(point: RestorePoint, now: Map<String, PackageState>, currentDns: String): RestorePlan {
        val wanted = point.packages.filter { it.installed }
        return RestorePlan(
            enable = wanted.filter { it.enabled && now[it.pkg]?.installed == true && now[it.pkg]?.enabled == false },
            reinstall = wanted.filter { now[it.pkg] != null && now[it.pkg]?.installed == false },
            missing = wanted.filter { now[it.pkg] == null },
            dns = point.dns.takeIf { it != currentDns },
        )
    }
}

/** Restore points of app and system state. App data (chats, photos) is not included: Android does not let apps read it. */
@Singleton
class RestorePoints @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val gateway: PrivilegedGateway,
    private val history: OperationHistoryRepository,
    private val inventory: AppInventoryRepository,
) {
    private val dir get() = File(context.filesDir, "restore_points").apply { mkdirs() }

    fun list(): List<RestorePoint> =
        dir.listFiles().orEmpty().mapNotNull { f -> runCatching { RestoreFormat.decode(f.readText()) }.getOrNull() }.sortedByDescending { it.createdAt }

    suspend fun create(label: String): RestorePoint = withContext(Dispatchers.IO) {
        val point = RestorePoint(System.currentTimeMillis(), label, currentDns(), current().values.sortedBy { it.pkg })
        save(point)
        point
    }

    fun save(point: RestorePoint) = File(dir, "${point.createdAt}.txt").writeText(RestoreFormat.encode(point))

    fun delete(point: RestorePoint) = File(dir, "${point.createdAt}.txt").delete()

    suspend fun plan(point: RestorePoint): RestorePlan = withContext(Dispatchers.IO) { RestoreFormat.plan(point, current(), currentDns()) }

    /** Needs Shizuku. Returns a summary. */
    suspend fun restore(plan: RestorePlan): String {
        var ok = 0
        val failed = mutableListOf<String>()
        for (p in plan.reinstall) if (gateway.restore(p.pkg).success) ok++ else failed += p.label
        for (p in plan.enable) if (gateway.enable(p.pkg).success) ok++ else failed += p.label
        plan.dns?.let { dns ->
            val r = if (dns == "automatic") gateway.setPrivateDns(PrivilegedCommands.PrivateDnsMode.AUTOMATIC, null)
            else gateway.setPrivateDns(PrivilegedCommands.PrivateDnsMode.HOSTNAME, dns.removePrefix("hostname:"))
            if (r.success) ok++ else failed += "Private DNS"
        }
        history.record(
            System.currentTimeMillis(), "android.restore", "RESTORE_POINT", if (failed.isEmpty()) "SUCCESS" else "FAILED",
            "Restored $ok items." + if (failed.isEmpty()) "" else " Failed: ${failed.joinToString()}",
        )
        inventory.refresh()
        return "Restored $ok item${if (ok == 1) "" else "s"}." + if (failed.isEmpty()) "" else " Android refused: ${failed.joinToString()}."
    }

    private fun current(): Map<String, PackageState> {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val infos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong()))
        } else {
            pm.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)
        }
        return infos.associate { info ->
            info.packageName to PackageState(
                info.packageName,
                runCatching { info.loadLabel(pm).toString() }.getOrDefault(info.packageName),
                installed = info.flags and ApplicationInfo.FLAG_INSTALLED != 0,
                enabled = info.enabled,
            )
        }
    }

    private fun currentDns(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return "automatic"
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val host = cm?.getLinkProperties(cm.activeNetwork)?.privateDnsServerName
        return if (host != null && PrivilegedCommands.isValidHostname(host)) "hostname:$host" else "automatic"
    }
}
