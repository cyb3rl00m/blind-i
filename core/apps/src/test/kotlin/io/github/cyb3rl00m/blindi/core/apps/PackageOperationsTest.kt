package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.database.OperationHistoryRepository
import io.github.cyb3rl00m.blindi.core.model.AppInventory
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.OperationRecord
import io.github.cyb3rl00m.blindi.core.model.PackageClassification
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.model.Vendor
import io.github.cyb3rl00m.blindi.core.model.Verification
import io.github.cyb3rl00m.blindi.core.shizuku.OperationResult
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedCommands
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class PackageOperationsTest {

    private fun app(pkg: String, risk: RiskClass, enabled: Boolean = true, installed: Boolean = true) = InstalledApp(
        pkg, pkg, "1", true, enabled, installed, null, false, emptyList(), emptyList(), Verification.VERIFIED, false,
        PackageClassification(risk, null, "", "", true),
    )

    private class FakeGateway(var succeed: Boolean = true) : PrivilegedGateway {
        override val status = MutableStateFlow<ShizukuStatus>(ShizukuStatus.Ready(2000, 13))
        val calls = mutableListOf<String>()
        override fun refreshStatus() = Unit
        override fun requestPermission() = Unit
        private fun r(call: String): OperationResult {
            calls += call
            return OperationResult(succeed, if (succeed) "ok" else "Failure [denied]")
        }
        override suspend fun disable(packageName: String) = r("disable $packageName")
        override suspend fun enable(packageName: String) = r("enable $packageName")
        override suspend fun uninstallForUser(packageName: String) = r("uninstall $packageName")
        override suspend fun restore(packageName: String) = r("restore $packageName")
        override suspend fun revoke(packageName: String, permission: String) = r("revoke $packageName $permission")
        override suspend fun setPrivateDns(mode: PrivilegedCommands.PrivateDnsMode, hostname: String?) = r("dns")
        override suspend fun setSuspended(packageName: String, suspended: Boolean) = r("suspend $packageName $suspended")
        override suspend fun forceStop(packageName: String) = r("stop $packageName")
    }

    private class FakeHistory : OperationHistoryRepository {
        val records = mutableListOf<OperationRecord>()
        override fun observe(): Flow<List<OperationRecord>> = flowOf(records)
        override suspend fun record(timestampEpochMillis: Long, packageName: String, action: String, outcome: String, details: String): Long {
            records += OperationRecord(records.size.toLong(), timestampEpochMillis, packageName, action, outcome, details)
            return records.size.toLong()
        }
    }

    /** Inventory whose next refresh returns [after]. */
    private class FakeInventory(before: List<InstalledApp>, var after: List<InstalledApp> = before) : AppInventoryRepository {
        override val state = MutableStateFlow(InventoryState(AppInventory(Vendor.SAMSUNG, before, true, 0)))
        override suspend fun refresh() {
            state.value = InventoryState(AppInventory(Vendor.SAMSUNG, after, true, 1))
        }
    }

    private val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)

    @Test
    fun criticalPackages_getNoDestructiveActions_andAreRefused() = runTest {
        val gms = app("com.google.android.gms", RiskClass.CRITICAL)
        val gateway = FakeGateway()
        val ops = PackageOperations(gateway, FakeHistory(), FakeInventory(listOf(gms)), clock)

        assertTrue(ops.availableActions(gms).none { it.destructive })
        val result = ops.perform(gms.packageName, PackageAction.DISABLE)

        assertEquals(Outcome.FAILED, result.outcome)
        assertTrue(gateway.calls.isEmpty())
    }

    @Test
    fun successfulDisable_isVerifiedAgainstAndroid_andRecorded() = runTest {
        val before = app("com.miui.analytics", RiskClass.SAFE_CANDIDATE)
        val history = FakeHistory()
        val ops = PackageOperations(FakeGateway(), history, FakeInventory(listOf(before), listOf(before.copy(enabled = false))), clock)

        val result = ops.perform(before.packageName, PackageAction.DISABLE)

        assertEquals(Outcome.SUCCESS, result.outcome)
        assertEquals("DISABLE", history.records.single().action)
        assertTrue(history.records.single().details.contains("pm enable"))
        assertTrue(ops.canUndo(history.records.single()))
    }

    @Test
    fun commandSuccessWithoutStateChange_isReportedUnverified_notSuccess() = runTest {
        val before = app("com.miui.analytics", RiskClass.SAFE_CANDIDATE)
        val ops = PackageOperations(FakeGateway(), FakeHistory(), FakeInventory(listOf(before)), clock)

        assertEquals(Outcome.UNVERIFIED, ops.perform(before.packageName, PackageAction.DISABLE).outcome)
    }

    @Test
    fun failedCommand_isRecordedAsFailed_andNotUndoable() = runTest {
        val before = app("com.miui.analytics", RiskClass.SAFE_CANDIDATE)
        val history = FakeHistory()
        val ops = PackageOperations(FakeGateway(succeed = false), history, FakeInventory(listOf(before)), clock)

        assertEquals(Outcome.FAILED, ops.perform(before.packageName, PackageAction.DISABLE).outcome)
        assertEquals("FAILED", history.records.single().outcome)
        assertFalse(ops.canUndo(history.records.single()))
    }

    @Test
    fun undo_reversesRecordedAction() = runTest {
        val disabled = app("com.miui.analytics", RiskClass.SAFE_CANDIDATE, enabled = false)
        val gateway = FakeGateway()
        val ops = PackageOperations(gateway, FakeHistory(), FakeInventory(listOf(disabled), listOf(disabled.copy(enabled = true))), clock)

        val outcome = ops.undo(OperationRecord(1, 0, disabled.packageName, "DISABLE", "SUCCESS", ""))

        assertEquals(Outcome.SUCCESS, outcome.outcome)
        assertEquals(listOf("enable com.miui.analytics"), gateway.calls)
    }

    @Test
    fun removedPackage_offersOnlyRestore() {
        val removed = app("com.facebook.appmanager", RiskClass.SAFE_CANDIDATE, installed = false)
        val ops = PackageOperations(FakeGateway(), FakeHistory(), FakeInventory(listOf(removed)), clock)
        assertEquals(listOf(PackageAction.RESTORE), ops.availableActions(removed))
    }
}
