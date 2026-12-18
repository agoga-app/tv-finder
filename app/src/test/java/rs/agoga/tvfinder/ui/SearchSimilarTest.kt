package rs.agoga.tvfinder.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.QueryState
import rs.agoga.tvfinder.domain.model.Suggestion
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.usecase.SimilarFinder
import rs.agoga.tvfinder.ui.search.SearchFocus
import rs.agoga.tvfinder.ui.search.SearchPhase
import rs.agoga.tvfinder.ui.search.SearchViewModel
import rs.agoga.tvfinder.ui.search.SimilarStatus
import rs.agoga.tvfinder.ui.search.searchConsumesBack
import rs.agoga.tvfinder.ui.search.searchRows
import rs.agoga.tvfinder.ui.title.TitleFocus
import rs.agoga.tvfinder.ui.title.WhereToWatch
import rs.agoga.tvfinder.ui.title.titleGrid

/** Priča 2.8 „Slično i dostupno“ na E1: kada se traži, kako izgleda faza, Back, Off, greška, E2 ulaz. */
class SearchSimilarTest {
    private object SavedKeys : KeyStorePort {
        private val saved = MutableStateFlow<KeyState>(KeyState.Saved("WXYZ"))
        override fun state(kind: KeyKind): StateFlow<KeyState> = saved
        override suspend fun read(kind: KeyKind): String? = null
        override suspend fun save(kind: KeyKind, value: String) = Unit
        override suspend fun remove(kind: KeyKind) = Unit
        override suspend fun markRejected(kind: KeyKind) = Unit
    }

    private val shogun = TitleCard(TitleRef(MediaType.TV, 1), "Shogun", "Shogun", 2024, "o", null)
    private val similar = TitleCard(TitleRef(MediaType.TV, 2), "Similar", "Similar", 2020, "o", null)
    private val netflix = Provider(8, "Netflix", null)
    private val found = SimilarFinder.Outcome.Found(
        listOf(Suggestion(similar, "Same era.")),
        mapOf(similar.ref to Availability(listOf(netflix), emptyList(), emptyList())),
    )

    /** Upit čiji jedini naslov nema nikakvu dostupnost u regionu (NothingStreaming). */
    private fun nothingStreaming(av: Availability = Availability.NONE) = { q: rs.agoga.tvfinder.domain.model.Query ->
        flowOf(QueryState(q.id, listOf(shogun), emptyList(), ClaudeStatus.Done, tmdbDone = true, availability = mapOf(shogun.ref to av)))
    }

    private fun vmWith(
        scope: kotlinx.coroutines.CoroutineScope,
        run: (rs.agoga.tvfinder.domain.model.Query) -> kotlinx.coroutines.flow.Flow<QueryState> = nothingStreaming(),
        find: suspend (List<TitleCard>) -> SimilarFinder.Outcome,
    ) = SearchViewModel(run, SavedKeys, testScope = scope, findSimilar = find)

    @Test fun nothingStreamingShowsSimilarRowAsResults() = runTest {
        val asked = mutableListOf<List<TitleCard>>()
        val vm = vmWith(backgroundScope) { asked += it; found }
        vm.onQueryChange("shogun")
        vm.submit()
        runCurrent()
        assertEquals(listOf(listOf(shogun)), asked)
        val phase = vm.state.value.phase as SearchPhase.Results
        assertTrue(phase.similar)
        assertEquals(listOf(similar), phase.suggestions.map { it.card })
        assertEquals(emptyList<TitleCard>(), phase.titles)
        assertEquals("original je sakriven, Show all ga vraća", 1, phase.hiddenCount)
        assertTrue(vm.state.value.focusFirstResult)
        assertTrue(SearchFocus.SHOW_ALL in searchRows(vm.state.value).flatten())

        vm.showAll()
        val all = vm.state.value.phase as SearchPhase.Results
        assertFalse(all.similar)
        assertEquals(listOf(shogun), all.titles)
    }

    @Test fun streamingResultsNeverAskForSimilar() = runTest {
        var calls = 0
        val streaming = Availability(listOf(netflix), emptyList(), emptyList())
        val vm = vmWith(backgroundScope, nothingStreaming(streaming)) { calls++; found }
        vm.onQueryChange("shogun")
        vm.submit()
        runCurrent()
        assertEquals(0, calls)
        assertFalse((vm.state.value.phase as SearchPhase.Results).similar)
    }

    @Test fun limitOffKeepsMessageWithHint() = runTest {
        val vm = vmWith(backgroundScope) { SimilarFinder.Outcome.Unavailable(AppError.LimitOff) }
        vm.onQueryChange("shogun")
        vm.submit()
        runCurrent()
        assertEquals(SearchPhase.NothingStreaming("shogun", null, SimilarStatus.OFF), vm.state.value.phase)
    }

    @Test fun emptyAndErrorsMapToShortStatus() = runTest {
        for ((outcome, status) in listOf(
            SimilarFinder.Outcome.Found(emptyList(), emptyMap()) to SimilarStatus.NONE,
            SimilarFinder.Outcome.Unavailable(AppError.SpendLimitReached) to SimilarStatus.LIMIT,
            SimilarFinder.Outcome.Unavailable(AppError.KeyMissing(Backend.ANTHROPIC)) to SimilarStatus.KEY,
            SimilarFinder.Outcome.Unavailable(AppError.Timeout(Backend.ANTHROPIC)) to SimilarStatus.FAILED,
        )) {
            val vm = vmWith(backgroundScope) { outcome }
            vm.onQueryChange("shogun")
            vm.submit()
            runCurrent()
            assertEquals(SearchPhase.NothingStreaming("shogun", null, status), vm.state.value.phase)
        }
    }

    @Test fun unexpectedExceptionIsFailedNotCrash() = runTest {
        val vm = vmWith(backgroundScope) { throw IllegalStateException("x-api-key: test-anthropic-key-NOTREAL") }
        vm.onQueryChange("shogun")
        vm.submit()
        runCurrent()
        assertEquals(SearchPhase.NothingStreaming("shogun", null, SimilarStatus.FAILED), vm.state.value.phase)
        assertFalse(vm.state.value.toString().contains("NOTREAL"))
    }

    @Test fun backWhileLookingCancelsAndKeepsMessage() = runTest {
        val cancelled = CompletableDeferred<Unit>()
        val vm = vmWith(backgroundScope) {
            try {
                awaitCancellation()
            } finally {
                cancelled.complete(Unit)
            }
        }
        vm.onQueryChange("shogun")
        vm.submit()
        runCurrent()
        assertEquals(SearchPhase.NothingStreaming("shogun", null, SimilarStatus.LOADING), vm.state.value.phase)
        assertTrue("Back u čekanju ostaje u aplikaciji i kad je fokus u polju", searchConsumesBack(vm.state.value, SearchFocus.QUERY))

        vm.cancel()
        runCurrent()
        assertTrue("traženje je prekinuto", cancelled.isCompleted)
        assertEquals(SearchPhase.NothingStreaming("shogun", null, SimilarStatus.NOT_ASKED), vm.state.value.phase)
        assertEquals("shogun", vm.state.value.query)
        assertFalse(searchConsumesBack(vm.state.value, SearchFocus.QUERY))
        // „Show all results“ i dalje radi.
        vm.showAll()
        assertEquals(listOf(shogun), (vm.state.value.phase as SearchPhase.Results).titles)
    }

    @Test fun newQueryWhileLookingDropsLateSimilar() = runTest {
        val gate = CompletableDeferred<SimilarFinder.Outcome>()
        var first = true
        val vm = vmWith(backgroundScope) { if (first) { first = false; gate.await() } else found }
        vm.onQueryChange("shogun")
        vm.submit()
        runCurrent()
        vm.onQueryChange("other")
        vm.submit()
        runCurrent()
        gate.complete(SimilarFinder.Outcome.Found(emptyList(), emptyMap()))
        runCurrent()
        val phase = vm.state.value.phase as SearchPhase.Results
        assertEquals("other", phase.text)
        assertTrue(phase.similar)
    }

    @Test fun titleScreenFindSimilarRunsSameFlow() = runTest {
        val asked = mutableListOf<List<TitleCard>>()
        val vm = vmWith(backgroundScope) { asked += it; found }
        vm.similarTo(shogun)
        runCurrent()
        assertEquals(listOf(listOf(shogun)), asked)
        assertEquals("Shogun", vm.state.value.query)
        val phase = vm.state.value.phase as SearchPhase.Results
        assertTrue(phase.similar)
        assertEquals("Shogun", phase.text)
    }

    @Test fun titleGridHasFindSimilarOnlyWhenNotInRegion() {
        val notIn = WhereToWatch.NotInRegion(emptyList(), emptyList())
        val withSimilar = titleGrid(notIn, similar = true)
        assertTrue(TitleFocus.SIMILAR in withSimilar)
        assertEquals(TitleFocus.BACK, withSimilar.move(TitleFocus.SIMILAR, rs.agoga.tvfinder.ui.focus.Direction.DOWN))
        assertFalse(TitleFocus.SIMILAR in titleGrid(notIn))
        assertFalse(TitleFocus.SIMILAR in titleGrid(WhereToWatch.NoneInstalled(listOf("Netflix"), emptyList(), emptyList()), similar = true))
    }

    // --- Ispravke po pregledu 2.8 (#290) ---

    /** M1: „Show all results“ dok se traži „Similar“ ostaje, kasni ishod (pun ili prazan) ga ne prepisuje. */
    @Test fun m1_showAllWhileLookingIsNotOverwritten() = runTest {
        for (late in listOf(found, SimilarFinder.Outcome.Found(emptyList(), emptyMap()))) {
            val gate = CompletableDeferred<SimilarFinder.Outcome>()
            val vm = vmWith(backgroundScope) { gate.await() }
            vm.onQueryChange("shogun")
            vm.submit()
            runCurrent()
            assertEquals(SearchPhase.NothingStreaming("shogun", null, SimilarStatus.LOADING), vm.state.value.phase)
            vm.showAll()
            gate.complete(late)
            runCurrent()
            val phase = vm.state.value.phase as SearchPhase.Results
            assertFalse(phase.similar)
            assertEquals(listOf(shogun), phase.titles)
            assertTrue(vm.state.value.showAll)
        }
    }

    /** M1, E2 put: isto posle „Find something similar“. */
    @Test fun m1_showAllAfterTitleScreenIsNotOverwritten() = runTest {
        val gate = CompletableDeferred<SimilarFinder.Outcome>()
        val vm = vmWith(backgroundScope) { gate.await() }
        vm.similarTo(shogun)
        runCurrent()
        vm.showAll()
        gate.complete(found)
        runCurrent()
        val phase = vm.state.value.phase as SearchPhase.Results
        assertFalse(phase.similar)
        assertEquals(listOf(shogun), phase.titles)
    }

    /** N1: glavni upit je dobio Claude grešku (CLAUDE_DOWN) -> „Similar“ odmah FAILED, 0 Claude poziva. */
    @Test fun n1_claudeDownSkipsSimilarCall() = runTest {
        var calls = 0
        val down = { q: rs.agoga.tvfinder.domain.model.Query ->
            flowOf(
                QueryState(
                    q.id, listOf(shogun), emptyList(), ClaudeStatus.Unavailable(AppError.ServiceDown(Backend.ANTHROPIC)),
                    tmdbDone = true, availability = mapOf(shogun.ref to Availability.NONE),
                ),
            )
        }
        val vm = vmWith(backgroundScope, down) { calls++; found }
        vm.onQueryChange("shogun")
        vm.submit()
        runCurrent()
        assertEquals(0, calls)
        val phase = vm.state.value.phase as SearchPhase.NothingStreaming
        assertEquals(SimilarStatus.FAILED, phase.similar)
    }

    /** N2: izmena upita dok se traži „Similar“ prekida traženje. */
    @Test fun n2_typingStopsSimilarLookup() = runTest {
        val cancelled = CompletableDeferred<Unit>()
        val vm = vmWith(backgroundScope) {
            try {
                awaitCancellation()
            } finally {
                cancelled.complete(Unit)
            }
        }
        vm.onQueryChange("shogun")
        vm.submit()
        runCurrent()
        vm.onQueryChange("sh")
        runCurrent()
        assertTrue(cancelled.isCompleted)
        assertEquals(SearchPhase.NothingStreaming("shogun", null, SimilarStatus.NOT_ASKED), vm.state.value.phase)
    }

    /** N5: E2 „Find something similar“ vraća na E1 sa fokusom u polju upita. */
    @Test fun n5_findSimilarFocusesQueryOnRoot() {
        val app = AppViewModel()
        app.navigate(rs.agoga.tvfinder.ui.Screen.Title(shogun), fromFocus = "t:tv:1")
        app.findSimilar(shogun)
        assertEquals(1, app.stack.value.size)
        assertEquals(SearchFocus.QUERY, app.stack.value.single().focusKey)
        assertEquals(shogun, app.similarRequest.value)
    }

    /**
     * Pad UI testa posle cf69036: lažni Claude u UI testu nije radio, upit je dobio CLAUDE_DOWN, pa N1 namerno nije
     * tražio „Similar“. Ovde: isti tok kao na ekranu (kucanje, potvrda, pa kasni onValueChange sa istim tekstom i
     * debounce žive pretrage) sa Claude-om koji radi -> „Similar“ stiže; isti tok sa CLAUDE_DOWN -> FAILED bez poziva.
     */
    @Test fun uiFlowTypeSubmitLateValueChangeStillCompletes() = runTest {
        for ((claude, expectSimilar) in listOf(ClaudeStatus.Done to true, ClaudeStatus.Unavailable(AppError.ServiceDown(Backend.ANTHROPIC)) to false)) {
            var calls = 0
            val run = { q: rs.agoga.tvfinder.domain.model.Query ->
                flowOf(QueryState(q.id, listOf(shogun), emptyList(), claude, tmdbDone = true, availability = mapOf(shogun.ref to Availability.NONE)))
            }
            val vm = SearchViewModel(run, SavedKeys, runLive = run, testScope = backgroundScope, findSimilar = { calls++; found })
            vm.onQueryChange("shogun")
            vm.submit()
            vm.onQueryChange("shogun")
            testScheduler.advanceTimeBy(SearchViewModel.LIVE_DEBOUNCE_MS + 1)
            runCurrent()
            if (expectSimilar) {
                assertEquals(1, calls)
                assertTrue((vm.state.value.phase as SearchPhase.Results).similar)
            } else {
                assertEquals(0, calls)
                assertEquals(SimilarStatus.FAILED, (vm.state.value.phase as SearchPhase.NothingStreaming).similar)
            }
        }
    }
}
