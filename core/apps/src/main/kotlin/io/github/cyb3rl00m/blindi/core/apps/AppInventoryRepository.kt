package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.AppInventory
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.PermissionGrant
import io.github.cyb3rl00m.blindi.core.model.Verification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

/** One package as read from the platform, before analysis. */
data class RawPackage(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val isSystem: Boolean,
    val enabled: Boolean,
    val installedForUser: Boolean,
    val installer: String?,
    /** Requested permission name to whether it is currently granted. */
    val permissions: List<Pair<String, Boolean>>,
    /** Manifest component class names, or null if the system refused to return them. */
    val components: List<String>?,
    val metaDataKeys: List<String>,
)

data class RawInventory(
    val manufacturer: String,
    val brand: String,
    val ownPackage: String,
    val packages: List<RawPackage>,
    val roles: SystemRoles,
    val fullVisibility: Boolean,
)

fun interface AppInventorySource {
    fun read(): RawInventory
}

/** Pure analysis of a raw inventory. Kept free of Android types so it is unit tested. */
object AppAnalyzer {
    fun analyze(raw: RawInventory, scannedAt: Long): AppInventory {
        val vendor = Vendors.detect(raw.manufacturer, raw.brand)
        val apps = raw.packages.map { p ->
            InstalledApp(
                packageName = p.packageName,
                label = p.label.ifBlank { p.packageName },
                versionName = p.versionName,
                isSystem = p.isSystem,
                enabled = p.enabled,
                installedForUser = p.installedForUser,
                installer = p.installer,
                requestsInternet = p.permissions.any { it.first == "android.permission.INTERNET" },
                sensitivePermissions = p.permissions.mapNotNull { (name, granted) ->
                    SensitivePermissions.groups[name]?.let { PermissionGrant(name, it, granted) }
                },
                trackers = p.components?.let { TrackerCatalog.detect(it, p.metaDataKeys) }.orEmpty(),
                trackerScan = if (p.components == null) Verification.UNKNOWN else Verification.VERIFIED,
                isGoogle = PackageCatalog.isGoogle(p.packageName),
                classification = PackageCatalog.classify(p.packageName, p.isSystem, vendor, raw.roles, raw.ownPackage),
            )
        }.sortedWith(compareBy({ it.label.lowercase() }, { it.packageName }))
        return AppInventory(vendor, apps, raw.fullVisibility, scannedAt)
    }
}

data class InventoryState(
    val inventory: AppInventory? = null,
    val scanning: Boolean = false,
    val error: String? = null,
)

interface AppInventoryRepository {
    val state: StateFlow<InventoryState>
    suspend fun refresh()
}

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppsDispatcher

@Singleton
class DefaultAppInventoryRepository @Inject constructor(
    private val source: AppInventorySource,
    private val clock: Clock,
    @param:AppsDispatcher private val io: CoroutineDispatcher,
) : AppInventoryRepository {

    private val _state = MutableStateFlow(InventoryState())
    override val state: StateFlow<InventoryState> = _state.asStateFlow()
    private val mutex = Mutex()

    override suspend fun refresh() {
        mutex.withLock {
            _state.update { it.copy(scanning = true, error = null) }
            try {
                val inventory = withContext(io) { AppAnalyzer.analyze(source.read(), clock.millis()) }
                _state.value = InventoryState(inventory = inventory)
            } catch (e: CancellationException) {
                _state.update { it.copy(scanning = false) }
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(scanning = false, error = "App scan failed (${e.javaClass.simpleName}).") }
            }
        }
    }
}
