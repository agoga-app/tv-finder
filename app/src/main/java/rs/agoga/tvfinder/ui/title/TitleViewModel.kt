package rs.agoga.tvfinder.ui.title

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.ui.ScreenViewModel
import rs.agoga.tvfinder.ui.pending.DetailsResult
import rs.agoga.tvfinder.ui.pending.InstalledAppsPort
import rs.agoga.tvfinder.ui.pending.LaunchOutcome
import rs.agoga.tvfinder.ui.pending.LaunchPlan
import rs.agoga.tvfinder.ui.pending.LaunchPlanner
import rs.agoga.tvfinder.ui.pending.LauncherPort
import rs.agoga.tvfinder.ui.pending.ServiceId
import rs.agoga.tvfinder.ui.pending.TitleCard
import rs.agoga.tvfinder.ui.pending.TitleDetails
import rs.agoga.tvfinder.ui.pending.TitleDetailsPort

/** Jedno dugme za gledanje: [plan] je poznat pre pritiska (AD-7), pa i oblik dugmeta (Watch on / Open). */
data class WatchButton(val service: ServiceId, val plan: LaunchPlan)

/** Usluga u redu „Also on“: [service] != null znači da je iz v1, ali nije instalirana. */
data class OtherOffer(val name: String, val notInstalled: Boolean)

sealed interface WhereToWatch {
    data object Loading : WhereToWatch
    data class Buttons(val buttons: List<WatchButton>, val alsoOn: List<OtherOffer>, val rent: List<String>, val buy: List<String>) : WhereToWatch
    data class NoneInstalled(val availableOn: List<String>, val rent: List<String>, val buy: List<String>) : WhereToWatch
    data class NotInSerbia(val rent: List<String>, val buy: List<String>) : WhereToWatch
    data object Failed : WhereToWatch
}

sealed interface TitleNav {
    data class SearchInApp(val service: ServiceId) : TitleNav
}

data class TitleUiState(
    val card: TitleCard,
    val details: TitleDetails? = null,
    val where: WhereToWatch = WhereToWatch.Loading,
    /** Usluga koja je nestala sa TV-a posle provere (EXPERIENCE.md: "Max wasn't found on this TV."). */
    val missingService: ServiceId? = null,
    val nav: TitleNav? = null,
)

/** E2 Title: detalji, dostupnost u RS i dugmad samo za instalirane usluge iz v1 (FR-5 – FR-9). */
class TitleViewModel(
    card: TitleCard,
    private val details: TitleDetailsPort,
    private val installedApps: InstalledAppsPort,
    private val planner: LaunchPlanner,
    private val launcher: LauncherPort,
    testScope: CoroutineScope? = null,
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(TitleUiState(card))
    val state: StateFlow<TitleUiState> = _state.asStateFlow()
    private var loading: Job? = null

    init {
        load()
    }

    fun load() {
        loading?.cancel()
        _state.update { it.copy(where = WhereToWatch.Loading) }
        loading = scope.launch {
            when (val result = details.details(_state.value.card.ref)) {
                is DetailsResult.Failed -> _state.update { it.copy(where = WhereToWatch.Failed) }
                is DetailsResult.Ok -> {
                    _state.update { it.copy(details = result.details) }
                    // Plan se ponovo računa kad se promeni skup instaliranih usluga (AD-7, AD-8).
                    installedApps.installed.collect { installed ->
                        _state.update { it.copy(where = where(result.details, installed)) }
                    }
                }
            }
        }
    }

    private suspend fun where(details: TitleDetails, installed: Set<ServiceId>): WhereToWatch {
        val a = details.availability
        val rent = a.rent.map { it.name }.distinct()
        val buy = a.buy.map { it.name }.distinct()
        val inV1 = a.flatrate.mapNotNull { it.service }.distinct().sortedBy { it.ordinal }
        val buttons = inV1.filter { it in installed }.map { WatchButton(it, planner.plan(details, it)) }
        val others = a.flatrate.filter { it.service == null || it.service !in installed }
            .map { OtherOffer(it.name, notInstalled = it.service != null) }
            .distinctBy { it.name }
        return when {
            buttons.isNotEmpty() -> WhereToWatch.Buttons(buttons, others, rent, buy)
            a.flatrate.isNotEmpty() -> WhereToWatch.NoneInstalled(others.map { it.name }, rent, buy)
            else -> WhereToWatch.NotInSerbia(rent, buy)
        }
    }

    fun watch(button: WatchButton) {
        _state.update { it.copy(missingService = null) }
        when (button.plan) {
            // Usluga se otvara na početku: prvo E3, da Aleksandar vidi naziv (EXPERIENCE.md).
            is LaunchPlan.Home -> _state.update { it.copy(nav = TitleNav.SearchInApp(button.service)) }
            is LaunchPlan.TitleLink -> when (launcher.launch(button.plan)) {
                LaunchOutcome.NeedsHome -> _state.update { it.copy(nav = TitleNav.SearchInApp(button.service)) }
                LaunchOutcome.ServiceUnavailable -> {
                    _state.update { it.copy(missingService = button.service) }
                    installedApps.refresh()
                }
                LaunchOutcome.OpenedTitle, LaunchOutcome.OpenedHome -> Unit
            }
        }
    }

    fun navConsumed() {
        _state.update { it.copy(nav = null) }
    }
}
