package rs.agoga.tvfinder.ui.search

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.ui.ScreenViewModel
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.KeyKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.model.Query
import rs.agoga.tvfinder.domain.model.QueryState
import rs.agoga.tvfinder.domain.model.Suggestion
import rs.agoga.tvfinder.domain.model.TitleCard

/** Traka iznad rezultata kad Claude ne radi (EXPERIENCE.md, „Kad Claude ne odgovori“). */
enum class SearchNotice { CLAUDE_DOWN, LIMIT_REACHED, LIMIT_OFF, CLAUDE_KEY_MISSING }

/** Greška zbog koje nema rezultata (EXPERIENCE.md, Prazno i greške). */
enum class SearchFailure { NO_INTERNET, TMDB_DOWN, TMDB_KEY_MISSING, TMDB_KEY_REJECTED }

sealed interface SearchPhase {
    data object Idle : SearchPhase
    data class Loading(val text: String) : SearchPhase

    /** [claudePending]: predlozi još stižu („Finding suggestions…“). */
    data class Results(
        val text: String,
        val titles: List<TitleCard>,
        val suggestions: List<Suggestion>,
        val claudePending: Boolean,
        val notice: SearchNotice?,
    ) : SearchPhase

    data class Empty(val text: String, val notice: SearchNotice?) : SearchPhase
    data class Failed(val text: String, val failure: SearchFailure) : SearchPhase
}

data class SearchUiState(
    val query: String = "",
    val phase: SearchPhase = SearchPhase.Idle,
    /** Nedostaje bar jedan ključ: E1 prikazuje poziv da se otvori ekran Keys. */
    val keysMissing: Boolean = false,
    /** Raste sa svakim upitom koji je dao rezultate. */
    val resultsSeq: Long = 0,
    /** Prvi rezultati potvrđenog upita su stigli, a fokus još nije prešao na prvu karticu. */
    val focusFirstResult: Boolean = false,
)

/** E1 Search (AD-3): upit ide u QueryRouter; novi upit otkazuje stari, stanje sa tuđim queryId se odbacuje. */
class SearchViewModel(
    /** QueryRouter.run (AD-3); funkcija, da JVM test ne treba TMDB i Claude. */
    private val runQuery: (Query) -> Flow<QueryState>,
    private val keyStore: KeyStorePort,
    /** QueryRouter.live: živa pretraga dok se kuca, samo TMDB (AD-3). */
    private val runLive: (Query) -> Flow<QueryState> = { kotlinx.coroutines.flow.emptyFlow() },
    testScope: CoroutineScope? = null,
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var nextQueryId = 1L
    private var running: Job? = null

    init {
        scope.launch {
            combine(KeyKind.entries.map { keyStore.state(it) }) { states -> states.any { it !is KeyState.Saved } }
                .collect { missing -> _state.update { s -> s.copy(keysMissing = missing) } }
        }
    }

    fun onQueryChange(text: String) {
        val clipped = text.take(MAX_QUERY)
        if (clipped == _state.value.query) return
        _state.update { it.copy(query = clipped) }
        // Živa pretraga: posle 3 slova i 300 ms (AD-3); fokus ostaje u polju.
        if (clipped.trim().length < LIVE_MIN_CHARS) return
        running?.cancel()
        val query = Query(nextQueryId++, clipped.trim())
        running = scope.launch {
            delay(LIVE_DEBOUNCE_MS)
            runLive(query).collect { qs ->
                if (qs.queryId != query.id) return@collect
                val phase = reduce(query.text, qs)
                if (phase is SearchPhase.Results) _state.update { it.copy(phase = phase) }
            }
        }
    }

    fun submit() {
        val text = _state.value.query.trim()
        if (text.isEmpty()) return
        running?.cancel()
        val query = Query(nextQueryId++, text)
        _state.update { it.copy(phase = SearchPhase.Loading(text)) }
        running = scope.launch {
            runQuery(query).collect { qs ->
                if (qs.queryId != query.id) return@collect
                val phase = reduce(text, qs)
                _state.update { s ->
                    val firstResults = phase is SearchPhase.Results && s.phase !is SearchPhase.Results
                    if (firstResults) {
                        s.copy(phase = phase, resultsSeq = s.resultsSeq + 1, focusFirstResult = true)
                    } else {
                        s.copy(phase = phase)
                    }
                }
            }
        }
    }

    fun firstResultFocused() {
        _state.update { it.copy(focusFirstResult = false) }
    }

    /** Back u čekanju prekida zahtev; upit ostaje u traci (EXPERIENCE.md, Čekanje). */
    fun cancel() {
        running?.cancel()
        _state.update { it.copy(phase = SearchPhase.Idle) }
    }

    companion object {
        const val MAX_QUERY = Query.MAX_LENGTH
        const val LIVE_MIN_CHARS = 3
        const val LIVE_DEBOUNCE_MS = 300L

        fun reduce(text: String, qs: QueryState): SearchPhase {
            val notice = (qs.claude as? ClaudeStatus.Unavailable)?.cause?.let(::noticeFor)
            val claudePending = qs.claude == ClaudeStatus.Pending
            val hasAny = qs.titles.isNotEmpty() || qs.suggestions.isNotEmpty()
            return when {
                hasAny -> SearchPhase.Results(text, qs.titles, qs.suggestions, claudePending, notice)
                qs.tmdbError != null && !claudePending -> SearchPhase.Failed(text, failureFor(qs.tmdbError))
                !qs.tmdbDone || claudePending -> SearchPhase.Loading(text)
                else -> SearchPhase.Empty(text, notice)
            }
        }

        private fun noticeFor(error: AppError): SearchNotice = when (error) {
            AppError.SpendLimitReached -> SearchNotice.LIMIT_REACHED
            AppError.LimitOff -> SearchNotice.LIMIT_OFF
            is AppError.KeyMissing, is AppError.KeyRejected -> SearchNotice.CLAUDE_KEY_MISSING
            else -> SearchNotice.CLAUDE_DOWN
        }

        private fun failureFor(error: AppError): SearchFailure = when (error) {
            AppError.NoNetwork -> SearchFailure.NO_INTERNET
            is AppError.KeyMissing -> if (error.which == Backend.TMDB) SearchFailure.TMDB_KEY_MISSING else SearchFailure.TMDB_DOWN
            is AppError.KeyRejected -> if (error.which == Backend.TMDB) SearchFailure.TMDB_KEY_REJECTED else SearchFailure.TMDB_DOWN
            else -> SearchFailure.TMDB_DOWN
        }
    }
}
