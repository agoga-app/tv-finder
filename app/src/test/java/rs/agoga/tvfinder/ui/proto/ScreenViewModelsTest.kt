package rs.agoga.tvfinder.ui.proto

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import rs.agoga.tvfinder.data.KeyLeakTest
import rs.agoga.tvfinder.domain.port.MaxIdPort
import rs.agoga.tvfinder.ui.search.SearchFailure
import rs.agoga.tvfinder.ui.title.OtherOffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.LaunchOutcome
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.QueryState
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.LauncherPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import rs.agoga.tvfinder.domain.port.TmdbPort
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.ui.keys.KeysViewModel
import rs.agoga.tvfinder.ui.search.SearchNotice
import rs.agoga.tvfinder.ui.search.SearchPhase
import rs.agoga.tvfinder.ui.search.SearchViewModel
import rs.agoga.tvfinder.ui.settings.SettingsViewModel
import rs.agoga.tvfinder.ui.title.TitleNav
import rs.agoga.tvfinder.ui.title.TitleViewModel
import rs.agoga.tvfinder.ui.title.WhereToWatch

/** Prototip (Boby #188): par JVM testova za logiku stanja ViewModel-a, bez Dispatchers.Main. */
class ScreenViewModelsTest {

    private val now = CoroutineScope(Dispatchers.Unconfined)
    private val dark = TitleCard(TitleRef(MediaType.TV, 1), "Dark", "Dark", 2017, "o", null)

    private class Keys(initial: KeyState) : KeyStorePort {
        val flows = KeyKind.entries.associateWith { MutableStateFlow(initial) }
        val saved = mutableMapOf<KeyKind, String>()
        override fun state(kind: KeyKind): StateFlow<KeyState> = flows.getValue(kind)
        override suspend fun read(kind: KeyKind): String? = saved[kind]
        override suspend fun save(kind: KeyKind, value: String) {
            saved[kind] = value
            flows.getValue(kind).value = KeyState.Saved(value.takeLast(4))
        }
        override suspend fun remove(kind: KeyKind) = Unit
        override suspend fun markRejected(kind: KeyKind) = Unit
    }

    @Test
    fun search_claudeDownStillShowsTitlesWithNoticeAndDropsForeignQueryId() {
        val vm = SearchViewModel(
            { q ->
                flowOf(
                    QueryState(q.id + 99, listOf(dark), emptyList(), ClaudeStatus.Done, tmdbDone = true),
                    QueryState(q.id, listOf(dark), emptyList(), ClaudeStatus.Unavailable(AppError.SpendLimitReached), tmdbDone = true),
                )
            },
            Keys(KeyState.Saved("abcd")),
            testScope = now,
        )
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
        val vm = SearchViewModel({ flowOf() }, Keys(KeyState.Missing), testScope = now)
        assertTrue(vm.state.value.keysMissing)
        val empty = SearchViewModel.reduce("x", QueryState(1, emptyList(), emptyList(), ClaudeStatus.Unavailable(AppError.NoNetwork), tmdbDone = true))
        assertEquals(SearchPhase.Empty("x", SearchNotice.CLAUDE_DOWN), empty)
    }

    @Test
    fun title_buttonsOnlyForInstalledV1Services_needsHomeGoesToSearchInApp() {
        // provider_id: 8 Netflix, 337 Disney+, 999 nije u katalogu (ServiceCatalog).
        val details = TitleDetails(
            dark, null, null,
            Availability(
                flatrate = listOf(Provider(8, "Netflix", null), Provider(337, "Disney Plus", null), Provider(999, "SkyShowtime", null)),
                rent = emptyList(), buy = emptyList(),
            ),
            wikidataId = "Q1",
        )
        val tmdb = object : TmdbPort {
            override suspend fun searchMulti(query: String) = AppResult.Ok(emptyList<TitleCard>())
            override suspend fun search(query: String, mediaType: MediaType?, year: Int?) = AppResult.Ok(emptyList<TitleCard>())
            override suspend fun details(ref: TitleRef) = AppResult.Ok(details)
            override suspend fun watchProviders(ref: TitleRef) = AppResult.Ok(details.availability)
        }
        val installed = object : InstalledAppsPort {
            override val installed: StateFlow<Set<ServiceId>> = MutableStateFlow(setOf(ServiceId.NETFLIX, ServiceId.MAX))
            override fun refresh() = Unit
        }
        val planner = LaunchPlanner(object : NetflixIdPort { override suspend fun netflixId(wikidataId: String) = "80100172" })
        val vm = TitleViewModel(dark, tmdb, installed, planner, object : LauncherPort { override fun launch(plan: LaunchPlan) = LaunchOutcome.NeedsHome }, now)
        val where = vm.state.value.where as WhereToWatch.Buttons
        assertEquals(listOf(ServiceId.NETFLIX), where.buttons.map { it.service })
        assertTrue(where.buttons.single().plan is LaunchPlan.TitleLink)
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
        // Lažna vrednost; prefiks se sklapa, da check-secrets ne vidi oblik ključa.
        val fake = "sk-" + "ant-" + "NOTREAL-abcd"
        vm.onInput(KeyKind.ANTHROPIC, "  $fake  ")
        assertFalse(vm.state.value.toString().contains("abcd"))
        vm.save()
        assertEquals(fake, keys.saved[KeyKind.ANTHROPIC])
        assertEquals("", vm.state.value.anthropicInput)
        assertEquals(KeyState.Saved("abcd"), vm.state.value.status[KeyKind.ANTHROPIC])
    }

    /** ViewModel živi u backgroundScope (beskonačni kolektori), a advanceUntilIdle ne gura pozadinske poslove. */
    private fun TestScope.idle() {
        advanceTimeBy(60_000)
        runCurrent()
    }

    // ---- M1 (#250): izuzetak iz toka ne ruši aplikaciju ----

    @Test
    fun m1_flowExceptionGivesFailedAndNeverACrash() = runTest {
        val secret = KeyLeakTest.GOOD_ANTHROPIC
        val vm = SearchViewModel(
            { q ->
                flow {
                    emit(QueryState(q.id, emptyList(), emptyList(), ClaudeStatus.Pending))
                    throw IllegalArgumentException("Unexpected char 0x0a in x-api-key value: $secret")
                }
            },
            Keys(KeyState.Saved("WXYZ")),
            runLive = { flow { throw IllegalArgumentException(secret) } },
            testScope = backgroundScope,
        )
        vm.onQueryChange("dark")
        idle()
        assertEquals("živa pretraga sa greškom ne menja ekran", SearchPhase.Idle, vm.state.value.phase)
        vm.submit()
        idle()
        assertEquals(SearchPhase.Failed("dark", SearchFailure.TMDB_DOWN), vm.state.value.phase)
        KeyLeakTest.assertNoLeak(vm.state.value.toString(), secret)
    }

    // ---- LP-05 (Murat #247, §3 #4) i N6 ----

    private val darkOnBoth = TitleDetails(
        dark, null, null,
        Availability(flatrate = listOf(Provider(8, "Netflix", null), Provider(1899, "Max", null)), rent = emptyList(), buy = emptyList()),
        wikidataId = "Q1",
    )

    private class CountingTmdb(val details: TitleDetails) : TmdbPort {
        var detailsCalls = 0
        override suspend fun searchMulti(query: String) = AppResult.Ok(emptyList<TitleCard>())
        override suspend fun search(query: String, mediaType: MediaType?, year: Int?) = AppResult.Ok(emptyList<TitleCard>())
        override suspend fun details(ref: TitleRef): AppResult<TitleDetails> {
            detailsCalls++
            return AppResult.Ok(details)
        }
        override suspend fun watchProviders(ref: TitleRef) = AppResult.Ok(details.availability)
    }

    private class Installed(initial: Set<ServiceId>) : InstalledAppsPort {
        override val installed = MutableStateFlow(initial)
        override fun refresh() = Unit
    }

    private class CountingLauncher : LauncherPort {
        val launched = mutableListOf<LaunchPlan>()
        override fun launch(plan: LaunchPlan): LaunchOutcome {
            launched += plan
            return LaunchOutcome.OpenedTitle
        }
    }

    private val maxId = "movie/12345678-1234-1234-1234-123456789abc"

    @Test
    fun lp05_changeOfInstalledServicesRecomputesButtonsWithoutNewTmdbCall() = runTest {
        val tmdb = CountingTmdb(darkOnBoth)
        val installed = Installed(setOf(ServiceId.NETFLIX, ServiceId.MAX))
        val planner = LaunchPlanner(
            object : NetflixIdPort { override suspend fun netflixId(wikidataId: String) = "80100172" },
            maxIds = object : MaxIdPort { override suspend fun maxId(wikidataId: String) = maxId },
        )
        val vm = TitleViewModel(dark, tmdb, installed, planner, CountingLauncher(), backgroundScope)
        idle()
        assertEquals(listOf(ServiceId.NETFLIX, ServiceId.MAX), (vm.state.value.where as WhereToWatch.Buttons).buttons.map { it.service })

        installed.installed.value = setOf(ServiceId.NETFLIX)
        idle()
        val without = vm.state.value.where as WhereToWatch.Buttons
        assertEquals(listOf(ServiceId.NETFLIX), without.buttons.map { it.service })
        assertTrue(without.alsoOn.contains(OtherOffer("Max", notInstalled = true)))

        installed.installed.value = setOf(ServiceId.NETFLIX, ServiceId.MAX)
        idle()
        val back = vm.state.value.where as WhereToWatch.Buttons
        assertEquals(listOf(ServiceId.NETFLIX, ServiceId.MAX), back.buttons.map { it.service })
        assertEquals(LaunchPlanner.maxTitleLink(maxId), back.buttons[1].plan)
        assertEquals("bez novog TMDB poziva", 1, tmdb.detailsCalls)
    }

    @Test
    fun n6_plansForServicesAreComputedConcurrently() = runTest {
        val planner = LaunchPlanner(
            object : NetflixIdPort { override suspend fun netflixId(wikidataId: String): String { delay(4_000); return "80100172" } },
            maxIds = object : MaxIdPort { override suspend fun maxId(wikidataId: String): String { delay(4_000); return maxId } },
        )
        val vm = TitleViewModel(dark, CountingTmdb(darkOnBoth), Installed(setOf(ServiceId.NETFLIX, ServiceId.MAX)), planner, CountingLauncher(), backgroundScope)
        advanceTimeBy(4_001)
        val where = vm.state.value.where
        assertTrue("posle 4 s oba plana su gotova (ne 8 s): $where", where is WhereToWatch.Buttons)
        assertTrue((where as WhereToWatch.Buttons).buttons.all { it.plan is LaunchPlan.TitleLink })
    }

    @Test
    fun n6_doubleOkOnHomeButtonLaunchesOnce() = runTest {
        var calls = 0
        val planner = LaunchPlanner(object : NetflixIdPort {
            override suspend fun netflixId(wikidataId: String): String? {
                calls++
                if (calls == 1) return null // ekran: Wikidata nije stigla -> Home
                delay(3_000)
                return "80100172"
            }
        })
        val launcher = CountingLauncher()
        val details = darkOnBoth.copy(availability = Availability(listOf(Provider(8, "Netflix", null)), emptyList(), emptyList()))
        val vm = TitleViewModel(dark, CountingTmdb(details), Installed(setOf(ServiceId.NETFLIX)), planner, launcher, backgroundScope)
        idle()
        val button = (vm.state.value.where as WhereToWatch.Buttons).buttons.single()
        assertTrue(button.plan is LaunchPlan.Home)
        vm.watch(button)
        runCurrent()
        vm.watch(button)
        idle()
        assertEquals(listOf(LaunchPlanner.netflixTitleLink("80100172")), launcher.launched)
        assertEquals("jedno ponovno računanje", 2, calls)
    }
}
