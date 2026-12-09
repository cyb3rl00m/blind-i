package io.github.cyb3rl00m.blindi.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.device.AuditState
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: DeviceAuditRepository,
) : ViewModel() {

    val state: StateFlow<AuditState> = repository.state

    init {
        val current = repository.state.value
        if (current.audit == null && !current.scanning) scan()
    }

    fun scan() {
        viewModelScope.launch { repository.refresh() }
    }
}
