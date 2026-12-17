package rs.agoga.tvfinder.ui.search

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.ui.ScreenViewModel
import rs.agoga.tvfinder.ui.pending.ApiKey
import rs.agoga.tvfinder.ui.pending.AppError
import rs.agoga.tvfinder.ui.pending.ClaudeStatus
import rs.agoga.tvfinder.ui.pending.KeyState
import rs.agoga.tvfinder.ui.pending.KeyStorePort
import rs.agoga.tvfinder.ui.pending.Query
import rs.agoga.tvfinder.ui.pending.QueryRouter
import rs.agoga.tvfinder.ui.pending.QueryState
import rs.agoga.tvfinder.ui.pending.Suggestion
import rs.agoga.tvfinder.ui.pending.TitleCard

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
    private val router: QueryRouter,
    private val keyStore: KeyStorePort,
    testScope: CoroutineScope? = null,
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var nextQueryId = 1L
    private var running: Job? = null

    init {
        scope.launch {
            keyStore.status.collect { keys ->
                _state.update { s -> s.copy(keysMissing = keys.values.any { it.state != KeyState.Saved }) }
            }
        }
    }

    fun onQueryChange(text: String) {
        _state.update { it.copy(query = text.take(MAX_QUERY)) }
    }

    fun submit() {
        val text = _state.value.query.trim()
        if (text.isEmpty()) return
        running?.cancel()
        val query = Query(nextQueryId++, text)
        _state.update { it.copy(phase = SearchPhase.Loading(text)) }
        running = scope.launch {
            router.run(query).collect { qs ->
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
        const val MAX_QUERY = 300

        fun reduce(text: String, qs: QueryState): SearchPhase {
            val notice = (qs.claude as? ClaudeStatus.Unavailable)?.cause?.let(::noticeFor)
            val claudePending = qs.claude == ClaudeStatus.Pending
            val hasAny = qs.titles.isNotEmpty() || qs.suggestions.isNotEmpty()
            return when {
                hasAny -> SearchPhase.Results(text, qs.titles, qs.suggestions, claudePending, notice)
                qs.titlesError != null && !claudePending -> SearchPhase.Failed(text, failureFor(qs.titlesError))
                qs.titlesLoading || claudePending -> SearchPhase.Loading(text)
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
            is AppError.KeyMissing -> if (error.which == ApiKey.TMDB) SearchFailure.TMDB_KEY_MISSING else SearchFailure.TMDB_DOWN
            is AppError.KeyRejected -> if (error.which == ApiKey.TMDB) SearchFailure.TMDB_KEY_REJECTED else SearchFailure.TMDB_DOWN
            else -> SearchFailure.TMDB_DOWN
        }
    }
}
