package rs.agoga.tvfinder.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.QueryState
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.ui.search.SearchFocus
import rs.agoga.tvfinder.ui.search.SearchPhase
import rs.agoga.tvfinder.ui.search.SearchUiState
import rs.agoga.tvfinder.ui.search.SearchViewModel
import rs.agoga.tvfinder.ui.search.searchConsumesBack

/** 5.6 / #194 (priča 2.5): Back tokom čekanja prekida upit, tekst upita ostaje. */
class SearchBackCancelTest {

    private object SavedKeys : KeyStorePort {
        private val saved = MutableStateFlow<KeyState>(KeyState.Saved("WXYZ"))
        override fun state(kind: KeyKind): StateFlow<KeyState> = saved
        override suspend fun read(kind: KeyKind): String? = null
        override suspend fun save(kind: KeyKind, value: String) = Unit
        override suspend fun remove(kind: KeyKind) = Unit
        override suspend fun markRejected(kind: KeyKind) = Unit
    }

    private val dark = TitleCard(TitleRef(MediaType.TV, 1), "Dark", "Dark", 2017, "o", null)

    @Test fun backWhileLoadingCancelsRequestAndKeepsQuery() = runTest {
        val cancelled = CompletableDeferred<Unit>()
        val vm = SearchViewModel(
            { q ->
                flow {
                    emit(QueryState(q.id, emptyList(), emptyList(), ClaudeStatus.Pending))
                    try {
                        awaitCancellation()
                    } finally {
                        cancelled.complete(Unit)
                    }
                }
            },
            SavedKeys,
            testScope = backgroundScope,
        )
        vm.onQueryChange("dark")
        vm.submit()
        runCurrent()
        assertEquals(SearchPhase.Loading("dark"), vm.state.value.phase)
        assertTrue("Back u čekanju ostaje u aplikaciji i kad je fokus u polju", searchConsumesBack(vm.state.value, SearchFocus.QUERY))
        assertTrue(searchConsumesBack(vm.state.value, SearchFocus.SETTINGS))

        vm.cancel()
        runCurrent()
        assertTrue("zahtev je prekinut", cancelled.isCompleted)
        assertEquals(SearchPhase.Idle, vm.state.value.phase)
        assertEquals("upit ostaje u traci", "dark", vm.state.value.query)
        assertFalse(vm.state.value.focusFirstResult)
        assertFalse("posle prekida drugi Back izlazi", searchConsumesBack(vm.state.value, SearchFocus.QUERY))

        // Isti upit se može odmah pokrenuti ponovo.
        vm.submit()
        runCurrent()
        assertEquals(SearchPhase.Loading("dark"), vm.state.value.phase)
    }

    @Test fun backWithResultsStillOnlyReturnsFocusToQuery() {
        val results = SearchUiState(query = "dark", phase = SearchPhase.Results("dark", listOf(dark), emptyList(), false, null))
        assertTrue(searchConsumesBack(results, "card"))
        assertFalse(searchConsumesBack(results, SearchFocus.QUERY))
        assertFalse(searchConsumesBack(SearchUiState(), SearchFocus.QUERY))
    }
}
