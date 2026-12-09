package io.github.cyb3rl00m.blindi.feature.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.apps.InventoryState
import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AppFilter(val label: String, val matches: (InstalledApp) -> Boolean) {
    USER("Yours", { !it.isSystem }),
    ALL("All", { true }),
    SYSTEM("Preinstalled", { it.isSystem }),
    GOOGLE("Google", { it.isGoogle }),
    SAFE("Safe to disable", { it.classification.risk == RiskClass.SAFE_CANDIDATE && it.enabled && it.installedForUser }),
    TRACKERS("Trackers", { it.trackers.isNotEmpty() }),
    DISABLED("Disabled or removed", { !it.enabled || !it.installedForUser }),
}

/** Pure filtering so the list logic is unit tested. */
fun filterApps(apps: List<InstalledApp>, filter: AppFilter, query: String): List<InstalledApp> {
    val q = query.trim().lowercase()
    return apps.filter { filter.matches(it) }
        .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
}

@HiltViewModel
class AppsViewModel @Inject constructor(
    private val repository: AppInventoryRepository,
) : ViewModel() {
    val state: StateFlow<InventoryState> = repository.state

    init {
        val current = repository.state.value
        if (current.inventory == null && !current.scanning) refresh()
    }

    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }
}
