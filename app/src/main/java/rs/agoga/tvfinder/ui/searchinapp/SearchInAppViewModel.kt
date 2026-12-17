package rs.agoga.tvfinder.ui.searchinapp

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rs.agoga.tvfinder.ui.ScreenViewModel
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.model.LaunchOutcome
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.domain.port.LauncherPort
import rs.agoga.tvfinder.domain.model.ServiceId

data class SearchInAppUiState(val serviceMissing: Boolean = false)

/** E3: otvara uslugu na početnom ekranu (LaunchPlan.Home, AD-7); Max na ekranu pretrage (#200 item 6). */
class SearchInAppViewModel(
    private val service: ServiceId,
    private val title: String,
    private val launcher: LauncherPort,
    private val installedApps: InstalledAppsPort,
    testScope: CoroutineScope? = null,
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(SearchInAppUiState())
    val state: StateFlow<SearchInAppUiState> = _state.asStateFlow()

    fun open() {
        val outcome = launcher.launch(LaunchPlanner.homePlan(service, title))
        val missing = outcome == LaunchOutcome.ServiceUnavailable
        _state.value = SearchInAppUiState(serviceMissing = missing)
        if (missing) installedApps.refresh()
    }
}
