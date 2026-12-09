package io.github.cyb3rl00m.blindi.core.flows

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.apps.AlternativeCatalog
import io.github.cyb3rl00m.blindi.core.apps.DistributionSource
import io.github.cyb3rl00m.blindi.core.apps.OpenSourceApp
import io.github.cyb3rl00m.blindi.core.ui.tryStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface InstallState {
    data object Idle : InstallState
    data class Downloading(val percent: Int) : InstallState
    data object Verifying : InstallState
    data object WaitingForUser : InstallState
    data object Installed : InstallState
    data class Failed(val message: String) : InstallState
}

/** Install progress shared with [InstallResultReceiver], which Android creates on its own. */
object InstallProgress {
    internal val state = MutableStateFlow<InstallState>(InstallState.Idle)
}

object FDroidSignature {
    const val PACKAGE = "org.fdroid.fdroid"

    /** Published at f-droid.org/docs/Release_Channels_and_Signing_Keys ("APK signing certificate fingerprint"). */
    const val CERT_SHA256 = "43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab"

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** True only for the F-Droid package signed by exactly F-Droid's published certificate. */
    fun matches(packageName: String?, certificates: List<ByteArray>): Boolean =
        packageName == PACKAGE && certificates.isNotEmpty() && certificates.all { sha256(it) == CERT_SHA256 }
}

/**
 * Downloads F-Droid from f-droid.org, refuses it unless the APK is signed by F-Droid's published key,
 * and hands it to Android's PackageInstaller, which asks the user to confirm.
 */
@Singleton
class FDroidInstaller @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    val state: StateFlow<InstallState> = InstallProgress.state.asStateFlow()

    fun isInstalled(): Boolean = AlternativeCatalog.fdroidClients.any { pkg ->
        try {
            context.packageManager.getApplicationInfo(pkg, 0).enabled
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    suspend fun install() = withContext(Dispatchers.IO) {
        val apk = File(context.cacheDir, "fdroid/F-Droid.apk")
        try {
            download(apk)
            InstallProgress.state.value = InstallState.Verifying
            verify(apk)
            InstallProgress.state.value = InstallState.WaitingForUser
            commit(apk)
        } catch (e: Exception) {
            InstallProgress.state.value = InstallState.Failed(e.message ?: e.javaClass.simpleName)
        } finally {
            apk.delete()
        }
    }

    private fun download(target: File) {
        target.parentFile?.mkdirs()
        val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
        client.newCall(Request.Builder().url(DOWNLOAD_URL).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("f-droid.org answered ${response.code}")
            if (response.request.url.scheme != "https") throw IOException("Redirected away from HTTPS")
            val body = response.body ?: throw IOException("Empty download")
            val total = body.contentLength()
            if (total > MAX_BYTES) throw IOException("Download larger than expected")
            var read = 0L
            body.byteStream().use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        read += n
                        if (read > MAX_BYTES) throw IOException("Download larger than expected")
                        out.write(buf, 0, n)
                        if (total > 0) InstallProgress.state.value = InstallState.Downloading((read * 100 / total).toInt())
                    }
                }
            }
        }
    }

    private fun verify(apk: File) {
        val pm = context.packageManager
        val info: PackageInfo = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apk.path, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNATURES)
        }) ?: throw IOException("The download is not a valid APK")
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.map { it.toByteArray() }.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.map { it.toByteArray() }.orEmpty()
        }
        if (!FDroidSignature.matches(info.packageName, certs)) {
            throw IOException("Signature check failed: this file is not signed by F-Droid. It was not installed.")
        }
    }

    private fun commit(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply { setAppPackageName(FDroidSignature.PACKAGE) }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("F-Droid.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val callback = PendingIntent.getBroadcast(
                context, sessionId, Intent(context, InstallResultReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(callback.intentSender)
        }
    }

    companion object {
        const val DOWNLOAD_URL = "https://f-droid.org/F-Droid.apk"
        private const val MAX_BYTES = 60L * 1024 * 1024
    }
}

/** Receives PackageInstaller results: shows Android's confirmation and reports the outcome. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                InstallProgress.state.value = InstallState.WaitingForUser
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let { context.tryStart(it) }
            }
            PackageInstaller.STATUS_SUCCESS -> InstallProgress.state.value = InstallState.Installed
            PackageInstaller.STATUS_FAILURE_ABORTED -> InstallProgress.state.value = InstallState.Failed("Installation cancelled.")
            else -> InstallProgress.state.value =
                InstallState.Failed(intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Installation failed.")
        }
    }
}

/**
 * Opens an app's page in F-Droid (or a compatible client), which verifies and installs it.
 * Returns a sentence describing what happened.
 */
/** True if [pkg] is installed for the current user. */
fun Context.isPackageInstalled(pkg: String): Boolean = try {
    packageManager.getApplicationInfo(pkg, 0)
    true
} catch (e: PackageManager.NameNotFoundException) {
    false
}

fun Context.openInstallSource(app: OpenSourceApp): String {
    val uri = Uri.parse(app.storePage)
    if (app.source == DistributionSource.FDROID) {
        for (client in AlternativeCatalog.fdroidClients) {
            if (tryStart(Intent(Intent.ACTION_VIEW, uri).setPackage(client))) return "Opened ${app.name} in F-Droid. Tap Install there."
        }
        tryStart(Intent(Intent.ACTION_VIEW, uri))
        return "F-Droid is not installed, so the page opened in your browser. Install F-Droid first for verified installs."
    }
    tryStart(Intent(Intent.ACTION_VIEW, uri))
    return "Opened the developer's official page."
}
