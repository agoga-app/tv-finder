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
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.RegionSource
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.usecase.RegionDetector
import rs.agoga.tvfinder.domain.usecase.RegionFilter

/** Traka iznad rezultata kad Claude ne radi (EXPERIENCE.md, „Kad Claude ne odgovori“). */
enum class SearchNotice { CLAUDE_DOWN, LIMIT_REACHED, LIMIT_OFF, CLAUDE_KEY_MISSING }

/** Greška zbog koje nema rezultata (EXPERIENCE.md, Prazno i greške). */
enum class SearchFailure { NO_INTERNET, TMDB_DOWN, TMDB_KEY_MISSING, TMDB_KEY_REJECTED }

sealed interface SearchPhase {
    data object Idle : SearchPhase
    data class Loading(val text: String) : SearchPhase

    /**
     * [claudePending]: predlozi još stižu („Finding suggestions…“). [titles] i [suggestions] su već filtrirani po
     * regionu (#202) osim kad je izabrano „Show all results“; [hiddenCount] je koliko je filter sakrio.
     */
    data class Results(
        val text: String,
        val titles: List<TitleCard>,
        val suggestions: List<Suggestion>,
        val claudePending: Boolean,
        val notice: SearchNotice?,
        val availability: Map<TitleRef, Availability> = emptyMap(),
        val hiddenCount: Int = 0,
    ) : SearchPhase

    /** Ima naslova, ali nijedan se ne gleda u regionu TV-a (#202): poruka + „Show all results“. */
    data class NothingStreaming(val text: String, val notice: SearchNotice?) : SearchPhase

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
    /** „Show all results“ (#202): prikaz bez filtera po regionu, do sledećeg upita. */
    val showAll: Boolean = false,
    /** Instalirane usluge iz kataloga: njihovi logoi idu prvi i istaknuti (#200). */
    val installed: Set<ServiceId> = emptySet(),
)

/** E1 Search (AD-3): upit ide u QueryRouter; novi upit otkazuje stari, stanje sa tuđim queryId se odbacuje. */
class SearchViewModel(
    /** QueryRouter.run (AD-3); funkcija, da JVM test ne treba TMDB i Claude. */
    private val runQuery: (Query) -> Flow<QueryState>,
    private val keyStore: KeyStorePort,
    /** QueryRouter.live: živa pretraga dok se kuca, samo TMDB (AD-3). */
    private val runLive: (Query) -> Flow<QueryState> = { kotlinx.coroutines.flow.emptyFlow() },
    testScope: CoroutineScope? = null,
    installedApps: StateFlow<Set<ServiceId>>? = null,
    /** Region TV-a (#202): samo za tekst poruka; filtriranje radi QueryRouter + [reduce]. */
    val region: DetectedRegion = DetectedRegion(RegionDetector.FALLBACK, RegionSource.DEFAULT),
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var nextQueryId = 1L
    private var running: Job? = null
    /** Poslednje stanje upita, da „Show all results“ ponovo izračuna fazu bez novog upita. */
    private var last: Pair<String, QueryState>? = null

    init {
        installedApps?.let { flow -> scope.launch { flow.collect { set -> _state.update { it.copy(installed = set) } } } }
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
                if (phase is SearchPhase.Results) {
                    last = query.text to qs
                    _state.update { it.copy(phase = phase, showAll = false) }
                }
            }
        }
    }

    fun submit() {
        val text = _state.value.query.trim()
        if (text.isEmpty()) return
        running?.cancel()
        val query = Query(nextQueryId++, text)
        last = null
        _state.update { it.copy(phase = SearchPhase.Loading(text), showAll = false) }
        running = scope.launch {
            runQuery(query).collect { qs ->
                if (qs.queryId != query.id) return@collect
                last = text to qs
                val phase = reduce(text, qs, _state.value.showAll)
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

    /** „Show all results“ (#202): isti upit, bez filtera po regionu; fokus ide na prvi rezultat. */
    fun showAll() {
        val (text, qs) = last ?: return
        val phase = reduce(text, qs, showAll = true)
        _state.update { s ->
            s.copy(phase = phase, showAll = true, resultsSeq = s.resultsSeq + 1, focusFirstResult = phase is SearchPhase.Results)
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

        fun reduce(text: String, qs: QueryState, showAll: Boolean = false): SearchPhase {
            val notice = (qs.claude as? ClaudeStatus.Unavailable)?.cause?.let(::noticeFor)
            val claudePending = qs.claude == ClaudeStatus.Pending
            val hasAny = qs.titles.isNotEmpty() || qs.suggestions.isNotEmpty()
            // #202: samo naslovi koji se gledaju u regionu TV-a, osim kad je izabrano „Show all results“.
            val streams = { ref: TitleRef -> showAll || RegionFilter.isStreaming(qs.availability[ref]) }
            val titles = qs.titles.filter { streams(it.ref) }
            val suggestions = qs.suggestions.filter { streams(it.card.ref) }
            val hidden = qs.titles.size - titles.size + qs.suggestions.size - suggestions.size
            val hasShown = titles.isNotEmpty() || suggestions.isNotEmpty()
            return when {
                hasShown -> SearchPhase.Results(text, titles, suggestions, claudePending, notice, qs.availability, hidden)
                hasAny && (claudePending || !qs.tmdbDone) -> SearchPhase.Loading(text)
                hasAny -> SearchPhase.NothingStreaming(text, notice)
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
