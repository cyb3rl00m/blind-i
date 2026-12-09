package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.database.OperationHistoryRepository
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.OperationRecord
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.shizuku.OperationResult
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

enum class PackageAction(val verb: String) {
    DISABLE("Disable"),
    ENABLE("Enable"),
    UNINSTALL_USER("Uninstall for this user"),
    RESTORE("Restore"),
    ;

    val destructive: Boolean get() = this == DISABLE || this == UNINSTALL_USER

    fun reverse(): PackageAction? = when (this) {
        DISABLE -> ENABLE
        UNINSTALL_USER -> RESTORE
        ENABLE, RESTORE -> null
    }
}

enum class Outcome { SUCCESS, FAILED, UNVERIFIED }

data class ActionOutcome(val outcome: Outcome, val message: String)

/**
 * Runs a privileged package change, checks the device afterwards, and records the result.
 * The recorded outcome is what Android reports after the change, not what the command claimed.
 */
@Singleton
class PackageOperations @Inject constructor(
    private val gateway: PrivilegedGateway,
    private val history: OperationHistoryRepository,
    private val inventory: AppInventoryRepository,
    private val clock: Clock,
) {

    /** Which actions make sense for this package right now. Critical packages get no destructive action. */
    fun availableActions(app: InstalledApp): List<PackageAction> = buildList {
        val critical = app.classification.risk == RiskClass.CRITICAL
        if (!app.installedForUser) {
            add(PackageAction.RESTORE)
            return@buildList
        }
        if (!app.enabled) add(PackageAction.ENABLE) else if (!critical) add(PackageAction.DISABLE)
        if (app.isSystem && !critical) add(PackageAction.UNINSTALL_USER)
    }

    /**
     * [expert] lets the user disable Google core services (see [TrackingCatalog.expertAllowed]) after an
     * explicit warning. It never unlocks any other critical package.
     */
    suspend fun perform(packageName: String, action: PackageAction, expert: Boolean = false): ActionOutcome {
        val app = inventory.state.value.inventory?.apps?.firstOrNull { it.packageName == packageName }
        val override = expert && packageName in TrackingCatalog.expertAllowed && action == PackageAction.DISABLE
        if (action.destructive && app?.classification?.risk == RiskClass.CRITICAL && !override) {
            return ActionOutcome(Outcome.FAILED, "BLIND-I does not change critical system components.")
        }
        val result: OperationResult = when (action) {
            PackageAction.DISABLE -> gateway.disable(packageName)
            PackageAction.ENABLE -> gateway.enable(packageName)
            PackageAction.UNINSTALL_USER -> gateway.uninstallForUser(packageName)
            PackageAction.RESTORE -> gateway.restore(packageName)
        }
        val outcome = if (!result.success) Outcome.FAILED else verify(packageName, action)
        val message = when (outcome) {
            Outcome.SUCCESS -> "${action.verb}: done."
            Outcome.UNVERIFIED -> "${action.verb}: the command finished, but Android does not report the expected state yet."
            Outcome.FAILED -> "${action.verb} failed: ${result.output}"
        }
        history.record(
            clock.millis(), packageName, action.name, outcome.name,
            result.output.take(500) + "\n" + guidance(action, packageName),
        )
        return ActionOutcome(outcome, message)
    }

    suspend fun revoke(packageName: String, permission: String): ActionOutcome {
        val result = gateway.revoke(packageName, permission)
        if (result.success) inventory.refresh()
        val outcome = if (result.success) Outcome.SUCCESS else Outcome.FAILED
        history.record(
            clock.millis(), packageName, "REVOKE:$permission", outcome.name,
            result.output.take(500) + "\nGrant it again in Android Settings → Apps → the app → Permissions.",
        )
        return ActionOutcome(outcome, if (result.success) "Permission revoked." else "Revoke failed: ${result.output}")
    }

    /** Reverses a recorded change, if it is reversible. */
    suspend fun undo(record: OperationRecord): ActionOutcome {
        val action = PackageAction.entries.firstOrNull { it.name == record.action }?.reverse()
            ?: return ActionOutcome(Outcome.FAILED, "This change cannot be undone automatically.")
        return perform(record.packageName, action)
    }

    fun canUndo(record: OperationRecord): Boolean =
        record.outcome != Outcome.FAILED.name && PackageAction.entries.firstOrNull { it.name == record.action }?.reverse() != null

    private suspend fun verify(packageName: String, action: PackageAction): Outcome {
        inventory.refresh()
        val app = inventory.state.value.inventory?.apps?.firstOrNull { it.packageName == packageName }
            ?: return if (action == PackageAction.UNINSTALL_USER) Outcome.SUCCESS else Outcome.UNVERIFIED
        val ok = when (action) {
            PackageAction.DISABLE -> !app.enabled
            PackageAction.ENABLE -> app.enabled
            PackageAction.UNINSTALL_USER -> !app.installedForUser
            PackageAction.RESTORE -> app.installedForUser
        }
        return if (ok) Outcome.SUCCESS else Outcome.UNVERIFIED
    }

    companion object {
        fun guidance(action: PackageAction, packageName: String): String = when (action) {
            PackageAction.DISABLE ->
                "To undo: BLIND-I → Settings → Change history → Undo, or Android Settings → Apps → $packageName → Enable. " +
                    "With ADB: pm enable --user 0 $packageName"
            PackageAction.UNINSTALL_USER ->
                "To undo: BLIND-I → Settings → Change history → Undo. With ADB: pm install-existing --user 0 $packageName. " +
                    "A factory reset also restores it. App data was kept."
            PackageAction.ENABLE, PackageAction.RESTORE -> "No further action needed."
        }
    }
}
