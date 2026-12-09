package io.github.cyb3rl00m.blindi.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.apps.InventoryState
import io.github.cyb3rl00m.blindi.core.apps.PrivacyScore
import io.github.cyb3rl00m.blindi.core.apps.PrivacyScoreCalculator
import io.github.cyb3rl00m.blindi.core.device.AuditState
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardState(val device: AuditState, val apps: InventoryState) {
    val score: PrivacyScore = PrivacyScoreCalculator.calculate(device.audit, apps.inventory)
    val scanning: Boolean get() = device.scanning || apps.scanning
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val deviceRepository: DeviceAuditRepository,
    private val appsRepository: AppInventoryRepository,
) : ViewModel() {

    val state: StateFlow<DashboardState> = combine(deviceRepository.state, appsRepository.state, ::DashboardState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DashboardState(deviceRepository.state.value, appsRepository.state.value))

    init {
        val device = deviceRepository.state.value
        val apps = appsRepository.state.value
        if (device.audit == null && !device.scanning) viewModelScope.launch { deviceRepository.refresh() }
        if (apps.inventory == null && !apps.scanning) viewModelScope.launch { appsRepository.refresh() }
    }

    fun scan() {
        viewModelScope.launch { deviceRepository.refresh() }
        viewModelScope.launch { appsRepository.refresh() }
    }
}
