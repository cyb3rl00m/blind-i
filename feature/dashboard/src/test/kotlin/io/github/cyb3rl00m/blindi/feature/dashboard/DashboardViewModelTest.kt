package io.github.cyb3rl00m.blindi.feature.dashboard

import io.github.cyb3rl00m.blindi.core.device.AuditState
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import io.github.cyb3rl00m.blindi.core.model.DeviceIdentity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private class FakeRepository(initial: AuditState) : DeviceAuditRepository {
        override val state = MutableStateFlow(initial)
        var refreshCount = 0
        override suspend fun refresh() {
            refreshCount++
        }
    }

    private val audit = DeviceAudit(DeviceIdentity("Vendor", "Model", "16", 36), emptyList(), 0)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun firstOpen_withoutAudit_startsScan() {
        val repo = FakeRepository(AuditState())
        DashboardViewModel(repo)
        assertEquals(1, repo.refreshCount)
    }

    @Test
    fun reopening_withExistingAudit_doesNotRescanAutomatically() {
        val repo = FakeRepository(AuditState(audit = audit))
        DashboardViewModel(repo)
        assertEquals(0, repo.refreshCount)
    }

    @Test
    fun scan_requestsRefresh_andStateComesFromRepository() {
        val repo = FakeRepository(AuditState(audit = audit))
        val viewModel = DashboardViewModel(repo)

        viewModel.scan()

        assertEquals(1, repo.refreshCount)
        val exposed: StateFlow<AuditState> = viewModel.state
        assertEquals(audit, exposed.value.audit)
    }
}
