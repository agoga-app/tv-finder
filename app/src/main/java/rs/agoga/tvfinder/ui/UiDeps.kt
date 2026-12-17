package rs.agoga.tvfinder.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import rs.agoga.tvfinder.ui.pending.ApiKey
import rs.agoga.tvfinder.ui.pending.AppSettings
import rs.agoga.tvfinder.ui.pending.Availability
import rs.agoga.tvfinder.ui.pending.ClaudeModel
import rs.agoga.tvfinder.ui.pending.ClaudeStatus
import rs.agoga.tvfinder.ui.pending.DetailsResult
import rs.agoga.tvfinder.ui.pending.InstalledAppsPort
import rs.agoga.tvfinder.ui.pending.KeyState
import rs.agoga.tvfinder.ui.pending.KeyStatus
import rs.agoga.tvfinder.ui.pending.KeyStorePort
import rs.agoga.tvfinder.ui.pending.LaunchOutcome
import rs.agoga.tvfinder.ui.pending.LaunchPlan
import rs.agoga.tvfinder.ui.pending.LaunchPlanner
import rs.agoga.tvfinder.ui.pending.LauncherPort
import rs.agoga.tvfinder.ui.pending.MediaType
import rs.agoga.tvfinder.ui.pending.ProviderOffer
import rs.agoga.tvfinder.ui.pending.Query
import rs.agoga.tvfinder.ui.pending.QueryRouter
import rs.agoga.tvfinder.ui.pending.QueryState
import rs.agoga.tvfinder.ui.pending.ServiceId
import rs.agoga.tvfinder.ui.pending.SettingsPort
import rs.agoga.tvfinder.ui.pending.SpendGuard
import rs.agoga.tvfinder.ui.pending.Suggestion
import rs.agoga.tvfinder.ui.pending.TitleCard
import rs.agoga.tvfinder.ui.pending.TitleDetails
import rs.agoga.tvfinder.ui.pending.TitleDetailsPort
import rs.agoga.tvfinder.ui.pending.TitleRef

/**
 * Sve što ekrani traže od ostatka aplikacije (AD-11: composable ne zove portove, ViewModel zove).
 * MainActivity ga pravi iz AppContainer-a (Amelia-data); do spajanja sa proto-data koristi [UiDeps.fake].
 */
class UiDeps(
    val queryRouter: QueryRouter,
    val titleDetails: TitleDetailsPort,
    val installedApps: InstalledAppsPort,
    val launchPlanner: LaunchPlanner,
    val launcher: LauncherPort,
    val keyStore: KeyStorePort,
    val settings: SettingsPort,
    val spendGuard: SpendGuard,
) {
    companion object {
        /** Lažni portovi za prototip pre spajanja: bez mreže, bez ključeva. */
        fun fake(): UiDeps {
            val keys = FakeKeyStore()
            return UiDeps(FakeRouter(), FakeDetails(), FakeInstalled(), FakePlanner(), FakeLauncher(), keys, FakeSettings(), FakeSpend())
        }
    }
}

private val fakeCards = listOf(
    TitleCard(TitleRef(MediaType.TV, 70523), "Dark", 2017, null),
    TitleCard(TitleRef(MediaType.MOVIE, 220289), "Coherence", 2013, null),
    TitleCard(TitleRef(MediaType.TV, 126308), "Shōgun", 2024, null),
)

private class FakeRouter : QueryRouter {
    override fun run(query: Query): Flow<QueryState> = flow {
        emit(QueryState(query.id, emptyList(), emptyList(), ClaudeStatus.Pending, titlesLoading = true))
        delay(400)
        val titles = fakeCards.filter { it.title.contains(query.text, ignoreCase = true) }.ifEmpty { fakeCards }
        emit(QueryState(query.id, titles, emptyList(), ClaudeStatus.Pending))
        delay(800)
        emit(QueryState(query.id, titles, listOf(Suggestion(fakeCards[1], "Same time-loop mystery, but only one season.")), ClaudeStatus.Done))
    }
}

private class FakeDetails : TitleDetailsPort {
    override suspend fun details(ref: TitleRef): DetailsResult {
        delay(300)
        val card = fakeCards.firstOrNull { it.ref == ref } ?: fakeCards.first()
        return DetailsResult.Ok(
            TitleDetails(
                card = card,
                originalTitle = null,
                overview = "A prototype overview. Real text comes from TMDB.",
                availability = Availability(
                    flatrate = listOf(ProviderOffer("Netflix", ServiceId.NETFLIX), ProviderOffer("Max", ServiceId.MAX), ProviderOffer("SkyShowtime", null)),
                    rent = listOf(ProviderOffer("Apple TV", null)),
                    buy = emptyList(),
                ),
            ),
        )
    }
}

private class FakeInstalled : InstalledAppsPort {
    override val installed: StateFlow<Set<ServiceId>> = MutableStateFlow(setOf(ServiceId.NETFLIX, ServiceId.MAX))
    override fun refresh() = Unit
}

private class FakePlanner : LaunchPlanner {
    override suspend fun plan(details: TitleDetails, service: ServiceId): LaunchPlan =
        if (service == ServiceId.NETFLIX) LaunchPlan.TitleLink(service, "fake") else LaunchPlan.Home(service, details.card.title)
}

private class FakeLauncher : LauncherPort {
    override fun launch(plan: LaunchPlan): LaunchOutcome =
        if (plan is LaunchPlan.TitleLink) LaunchOutcome.NeedsHome else LaunchOutcome.OpenedHome
}

private class FakeKeyStore : KeyStorePort {
    private val state = MutableStateFlow(ApiKey.entries.associateWith { KeyStatus(KeyState.Missing, null) })
    override val status: StateFlow<Map<ApiKey, KeyStatus>> = state.asStateFlow()
    override suspend fun save(which: ApiKey, value: String) {
        state.update { it + (which to KeyStatus(KeyState.Saved, value.takeLast(4))) }
    }
}

private class FakeSettings : SettingsPort {
    private val state = MutableStateFlow(AppSettings())
    override val settings: StateFlow<AppSettings> = state.asStateFlow()
    override suspend fun setModel(model: ClaudeModel) = state.update { it.copy(model = model) }
    override suspend fun setLimit(limitUsd: Int?) = state.update { it.copy(limitUsd = limitUsd) }
}

private class FakeSpend : SpendGuard {
    override val spentThisMonthMicros: StateFlow<Long> = MutableStateFlow(1_200_000L)
}
