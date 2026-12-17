package rs.agoga.tvfinder.ui.proto

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.ui.UiDeps
import rs.agoga.tvfinder.ui.keys.KeysViewModel
import rs.agoga.tvfinder.ui.pending.ApiKey
import rs.agoga.tvfinder.ui.pending.AppError
import rs.agoga.tvfinder.ui.pending.Availability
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
import rs.agoga.tvfinder.ui.pending.TitleCard
import rs.agoga.tvfinder.ui.pending.TitleDetails
import rs.agoga.tvfinder.ui.pending.TitleDetailsPort
import rs.agoga.tvfinder.ui.pending.TitleRef
import rs.agoga.tvfinder.ui.search.SearchPhase
import rs.agoga.tvfinder.ui.search.SearchNotice
import rs.agoga.tvfinder.ui.search.SearchViewModel
import rs.agoga.tvfinder.ui.settings.SettingsViewModel
import rs.agoga.tvfinder.ui.title.TitleNav
import rs.agoga.tvfinder.ui.title.TitleViewModel
import rs.agoga.tvfinder.ui.title.WhereToWatch

/** Prototip (Boby #188): par JVM testova za logiku stanja ViewModel-a, bez Dispatchers.Main. */
class ScreenViewModelsTest {

    private val now = CoroutineScope(Dispatchers.Unconfined)
    private val dark = TitleCard(TitleRef(MediaType.TV, 1), "Dark", 2017, null)

    private class Keys(state: KeyState) : KeyStorePort {
        override val status = MutableStateFlow(ApiKey.entries.associateWith { KeyStatus(state, null) })
        val saved = mutableMapOf<ApiKey, String>()
        override suspend fun save(which: ApiKey, value: String) {
            saved[which] = value
            status.value = status.value + (which to KeyStatus(KeyState.Saved, value.takeLast(4)))
        }
    }

    @Test
    fun search_claudeDownStillShowsTitlesWithNoticeAndDropsForeignQueryId() {
        val router = object : QueryRouter {
            override fun run(query: Query): Flow<QueryState> = flowOf(
                QueryState(query.id + 99, listOf(dark), emptyList(), ClaudeStatus.Done),
                QueryState(query.id, listOf(dark), emptyList(), ClaudeStatus.Unavailable(AppError.SpendLimitReached)),
            )
        }
        val vm = SearchViewModel(router, Keys(KeyState.Saved), now)
        assertFalse(vm.state.value.keysMissing)
        vm.onQueryChange("dark")
        vm.submit()
        val phase = vm.state.value.phase as SearchPhase.Results
        assertEquals(listOf(dark), phase.titles)
        assertEquals(SearchNotice.LIMIT_REACHED, phase.notice)
        assertTrue("fokus ide na prvu karticu", vm.state.value.focusFirstResult)
    }

    @Test
    fun search_missingKeysShowPromptAndEmptyClaudeDownResult() {
        val vm = SearchViewModel(UiDeps.fake().queryRouter, Keys(KeyState.Missing), now)
        assertTrue(vm.state.value.keysMissing)
        val empty = SearchViewModel.reduce("x", QueryState(1, emptyList(), emptyList(), ClaudeStatus.Unavailable(AppError.NoNetwork)))
        assertEquals(SearchPhase.Empty("x", SearchNotice.CLAUDE_DOWN), empty)
    }

    @Test
    fun title_buttonsOnlyForInstalledV1Services_needsHomeGoesToSearchInApp() {
        val details = TitleDetails(
            dark, null, "o",
            Availability(
                flatrate = listOf(ProviderOffer("Netflix", ServiceId.NETFLIX), ProviderOffer("Disney+", ServiceId.DISNEY_PLUS), ProviderOffer("SkyShowtime", null)),
                rent = emptyList(), buy = emptyList(),
            ),
        )
        val installed = object : InstalledAppsPort {
            override val installed: StateFlow<Set<ServiceId>> = MutableStateFlow(setOf(ServiceId.NETFLIX, ServiceId.MAX))
            var refreshed = 0
            override fun refresh() { refreshed++ }
        }
        val vm = TitleViewModel(
            dark,
            object : TitleDetailsPort { override suspend fun details(ref: TitleRef) = DetailsResult.Ok(details) },
            installed,
            object : LaunchPlanner { override suspend fun plan(details: TitleDetails, service: ServiceId) = LaunchPlan.TitleLink(service, "u") },
            object : LauncherPort { override fun launch(plan: LaunchPlan) = LaunchOutcome.NeedsHome },
            now,
        )
        val where = vm.state.value.where as WhereToWatch.Buttons
        assertEquals(listOf(ServiceId.NETFLIX), where.buttons.map { it.service })
        assertEquals(listOf("Disney+" to true, "SkyShowtime" to false), where.alsoOn.map { it.name to it.notInstalled })
        vm.watch(where.buttons.single())
        assertEquals(TitleNav.SearchInApp(ServiceId.NETFLIX), vm.state.value.nav)
        vm.navConsumed()
        assertNull(vm.state.value.nav)
    }

    @Test
    fun settings_limitStepsAndMoney() {
        assertEquals(6, SettingsViewModel.nextLimit(5, up = true))
        assertEquals(null, SettingsViewModel.nextLimit(1, up = false))
        assertEquals(1, SettingsViewModel.nextLimit(null, up = true))
        assertEquals(50, SettingsViewModel.nextLimit(50, up = true))
        assertEquals("$1.20", SettingsViewModel.usd(1_200_000))
        assertEquals("$0.01", SettingsViewModel.usd(1_324))
    }

    @Test
    fun keys_saveClearsInputsAndNeverPrintsThem() {
        val keys = Keys(KeyState.Missing)
        val vm = KeysViewModel(keys, now)
        vm.onInput(ApiKey.ANTHROPIC, "  test-value-abcd  ")
        assertFalse(vm.state.value.toString().contains("abcd"))
        vm.save()
        assertEquals("test-value-abcd", keys.saved[ApiKey.ANTHROPIC])
        assertEquals("", vm.state.value.anthropicInput)
        assertEquals(KeyStatus(KeyState.Saved, "abcd"), vm.state.value.status[ApiKey.ANTHROPIC])
    }
}
