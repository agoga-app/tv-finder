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
}
