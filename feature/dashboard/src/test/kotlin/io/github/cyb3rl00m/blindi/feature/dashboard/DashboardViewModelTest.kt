package io.github.cyb3rl00m.blindi.feature.dashboard

import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.apps.InventoryState
import io.github.cyb3rl00m.blindi.core.device.AuditState
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import io.github.cyb3rl00m.blindi.core.model.AppInventory
import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import io.github.cyb3rl00m.blindi.core.model.DeviceIdentity
import io.github.cyb3rl00m.blindi.core.model.Vendor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private class FakeDevice(initial: AuditState) : DeviceAuditRepository {
        override val state = MutableStateFlow(initial)
        var refreshes = 0
        override suspend fun refresh() { refreshes++ }
    }

    private class FakeApps(initial: InventoryState) : AppInventoryRepository {
        override val state = MutableStateFlow(initial)
        var refreshes = 0
        override suspend fun refresh() { refreshes++ }
    }

    private val audit = DeviceAudit(DeviceIdentity("Vendor", "Model", "16", 36), emptyList(), 0)
    private val inventory = AppInventory(Vendor.OTHER, emptyList(), true, 0)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun firstOpen_withoutData_scansDeviceAndApps() {
        val device = FakeDevice(AuditState())
        val apps = FakeApps(InventoryState())
        DashboardViewModel(device, apps)
        assertEquals(1, device.refreshes)
        assertEquals(1, apps.refreshes)
    }

    @Test
    fun reopening_withExistingData_doesNotRescan() {
        val device = FakeDevice(AuditState(audit = audit))
        val apps = FakeApps(InventoryState(inventory = inventory))
        DashboardViewModel(device, apps)
        assertEquals(0, device.refreshes)
        assertEquals(0, apps.refreshes)
    }

    @Test
    fun scan_refreshesBoth_andScoreIsAbsentWithoutEvaluableChecks() {
        val device = FakeDevice(AuditState(audit = audit))
        val apps = FakeApps(InventoryState(inventory = inventory))
        val viewModel = DashboardViewModel(device, apps)

        viewModel.scan()

        assertEquals(1, device.refreshes)
        assertEquals(1, apps.refreshes)
        // Empty audit and inventory: nothing verifiable, so no score is shown.
        assertNull(viewModel.state.value.score.value)
    }
}
