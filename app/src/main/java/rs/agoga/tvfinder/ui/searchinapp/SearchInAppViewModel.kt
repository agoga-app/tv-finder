package rs.agoga.tvfinder.ui.searchinapp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rs.agoga.tvfinder.ui.ScreenViewModel
import rs.agoga.tvfinder.ui.pending.InstalledAppsPort
import rs.agoga.tvfinder.ui.pending.LaunchOutcome
import rs.agoga.tvfinder.ui.pending.LaunchPlan
import rs.agoga.tvfinder.ui.pending.LauncherPort
import rs.agoga.tvfinder.ui.pending.ServiceId

data class SearchInAppUiState(val serviceMissing: Boolean = false)

/** E3: otvara uslugu na početnom ekranu (LaunchPlan.Home, AD-7). */
class SearchInAppViewModel(
    private val service: ServiceId,
    private val title: String,
    private val launcher: LauncherPort,
    private val installedApps: InstalledAppsPort,
) : ScreenViewModel() {

    private val _state = MutableStateFlow(SearchInAppUiState())
    val state: StateFlow<SearchInAppUiState> = _state.asStateFlow()

    fun open() {
        val outcome = launcher.launch(LaunchPlan.Home(service, title))
        val missing = outcome == LaunchOutcome.ServiceUnavailable
        _state.value = SearchInAppUiState(serviceMissing = missing)
        if (missing) installedApps.refresh()
    }
}
