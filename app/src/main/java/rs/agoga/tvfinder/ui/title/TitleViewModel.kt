package rs.agoga.tvfinder.ui.title

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.ui.ScreenViewModel
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.usecase.AvailabilityResolver
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.model.LaunchOutcome
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.domain.port.LauncherPort
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.port.TmdbPort

/** Jedno dugme za gledanje: [plan] je poznat pre pritiska (AD-7), pa i oblik dugmeta (Watch on / Open). */
data class WatchButton(val service: ServiceId, val plan: LaunchPlan)

/** Usluga u redu „Also on“: [service] != null znači da je iz v1, ali nije instalirana. */
data class OtherOffer(val name: String, val notInstalled: Boolean)

sealed interface WhereToWatch {
    data object Loading : WhereToWatch
    data class Buttons(val buttons: List<WatchButton>, val alsoOn: List<OtherOffer>, val rent: List<String>, val buy: List<String>) : WhereToWatch
    data class NoneInstalled(val availableOn: List<String>, val rent: List<String>, val buy: List<String>) : WhereToWatch
    data class NotInRegion(val rent: List<String>, val buy: List<String>) : WhereToWatch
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
    private val tmdb: TmdbPort,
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
            when (val result = tmdb.details(_state.value.card.ref)) {
                is AppResult.Err -> _state.update { it.copy(where = WhereToWatch.Failed) }
                is AppResult.Ok -> {
                    val details = result.value
                    _state.update { it.copy(details = details) }
                    // Plan se ponovo računa kad se promeni skup instaliranih usluga (AD-7, AD-8).
                    installedApps.installed.collect { installed ->
                        _state.update { it.copy(where = where(details, installed)) }
                    }
                }
            }
        }
    }

    private suspend fun where(details: TitleDetails, installed: Set<ServiceId>): WhereToWatch {
        // Mapiranje provider_id -> usluga radi samo AvailabilityResolver (AD-5).
        val r = AvailabilityResolver.resolve(details.availability)
        val rent = r.rent.map { it.name }.distinct()
        val buy = r.buy.map { it.name }.distinct()
        // N6 (pregled 5.1): planovi za usluge se računaju istovremeno (svaki čeka Wikidata do 5 s), ne jedan za drugim.
        val buttons = coroutineScope {
            r.subscription.filter { it in installed }.map { async { WatchButton(it, planner.plan(it, details)) } }.awaitAll()
        }
        val others = (
            r.subscription.filter { it !in installed }.map { OtherOffer(ServiceCatalog[it].displayName, notInstalled = true) } +
                r.otherSubscription.map { OtherOffer(it.name, notInstalled = false) }
            ).distinctBy { it.name }
        return when {
            buttons.isNotEmpty() -> WhereToWatch.Buttons(buttons, others, rent, buy)
            r.subscription.isNotEmpty() || r.otherSubscription.isNotEmpty() -> WhereToWatch.NoneInstalled(others.map { it.name }, rent, buy)
            else -> WhereToWatch.NotInRegion(rent, buy)
        }
    }

    /** Ponovno računanje plana posle pritiska na Home dugme (N6: drugi OK dok ovo traje se zanemaruje). */
    private var pressing: Job? = null

    fun watch(button: WatchButton) {
        if (pressing?.isActive == true) return
        _state.update { it.copy(missingService = null) }
        when (button.plan) {
            // #202 item 8: plan je možda Home samo zato što Wikidata nije stigla u roku dok se ekran crtao
            // (prva TLS veza ka www.wikidata.org na TV-u). Pre E3 se plan računa ponovo, sa dužim rokom.
            is LaunchPlan.Home -> {
                val details = _state.value.details
                if (details == null || !planner.canLinkTitle(button.service, details)) {
                    _state.update { it.copy(nav = TitleNav.SearchInApp(button.service)) }
                    return
                }
                pressing = scope.launch {
                    when (val again = planner.plan(button.service, details, LaunchPlanner.PRESS_DEADLINE_MS)) {
                        is LaunchPlan.TitleLink -> launchLink(WatchButton(button.service, again))
                        is LaunchPlan.Home -> _state.update { it.copy(nav = TitleNav.SearchInApp(button.service)) }
                    }
                }
            }
            is LaunchPlan.TitleLink -> launchLink(button)
        }
    }

    private fun launchLink(button: WatchButton) {
        when (launcher.launch(button.plan)) {
            LaunchOutcome.NeedsHome -> _state.update { it.copy(nav = TitleNav.SearchInApp(button.service)) }
            LaunchOutcome.ServiceUnavailable -> {
                _state.update { it.copy(missingService = button.service) }
                installedApps.refresh()
            }
            LaunchOutcome.OpenedTitle, LaunchOutcome.OpenedHome -> Unit
        }
    }

    fun navConsumed() {
        _state.update { it.copy(nav = null) }
    }
}
