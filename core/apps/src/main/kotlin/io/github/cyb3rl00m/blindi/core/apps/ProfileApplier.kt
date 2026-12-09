package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.database.OperationHistoryRepository
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedCommands
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

data class ItemResult(val title: String, val outcome: Outcome, val message: String)

/** Applies confirmed plan items one by one; every change is verified and recorded. */
@Singleton
class ProfileApplier @Inject constructor(
    private val operations: PackageOperations,
    private val gateway: PrivilegedGateway,
    private val history: OperationHistoryRepository,
    private val clock: Clock,
) {
    suspend fun apply(items: List<PlanItem>, onResult: (ItemResult) -> Unit = {}): List<ItemResult> {
        val results = mutableListOf<ItemResult>()
        for (item in items) {
            val result = when (val action = item.action) {
                is PlanAction.DisablePackage -> operations.perform(action.packageName, PackageAction.DISABLE)
                    .let { ItemResult(item.title, it.outcome, it.message) }
                is PlanAction.SetPrivateDns -> {
                    val r = gateway.setPrivateDns(PrivilegedCommands.PrivateDnsMode.HOSTNAME, action.hostname)
                    val outcome = if (r.success) Outcome.SUCCESS else Outcome.FAILED
                    history.record(
                        clock.millis(), "android.settings", "PRIVATE_DNS", outcome.name,
                        "Profile change · ${action.hostname}\n${r.output.take(300)}\nTo undo: Privacy → Secure DNS.",
                    )
                    ItemResult(item.title, outcome, if (r.success) "Private DNS set." else "Failed: ${r.output}")
                }
                is PlanAction.Manual -> continue
            }
            results += result
            onResult(result)
        }
        return results
    }
}
