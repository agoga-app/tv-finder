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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlin.coroutines.cancellation.CancellationException
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.PhoneInputPort
import rs.agoga.tvfinder.domain.port.PhoneInputSession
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
import rs.agoga.tvfinder.domain.usecase.SimilarFinder

/** Traka iznad rezultata kad Claude ne radi (EXPERIENCE.md, „Kad Claude ne odgovori“). */
enum class SearchNotice { CLAUDE_DOWN, LIMIT_REACHED, LIMIT_OFF, CLAUDE_KEY_MISSING }

/**
 * Priča 2.8 „Slično i dostupno“: stanje reda „Similar, streaming in <zemlja>“ ispod poruke where_nothing_streaming.
 * Kad stignu predlozi, faza postaje [SearchPhase.Results] sa `similar = true`; ovde ostaju samo stanja bez kartica.
 */
enum class SimilarStatus {
    /** Nije traženo (živa pretraga, „Show all“) ili je prekinuto Back-om. */
    NOT_ASKED,
    LOADING,

    /** Claude je odgovorio, ali nijedan predlog nije na podržanoj usluzi u regionu. */
    NONE,

    /** Limit Off: zahtev nije poslat (SpendGuard). */
    OFF,

    /** Limit dostignut: zahtev nije poslat. */
    LIMIT,

    /** Nema Claude ključa ili je odbijen. */
    KEY,

    /** Greška ili rok (12 s). */
    FAILED,
}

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
        /** Priča 2.8: [suggestions] su „Similar, streaming in <zemlja>“ za upit koji ništa ne strimuje. */
        val similar: Boolean = false,
    ) : SearchPhase

    /** Ima naslova, ali nijedan se ne gleda u regionu TV-a (#202): poruka + „Show all results“. */
    data class NothingStreaming(
        val text: String,
        val notice: SearchNotice?,
        val similar: SimilarStatus = SimilarStatus.NOT_ASKED,
    ) : SearchPhase

    data class Empty(val text: String, val notice: SearchNotice?) : SearchPhase
    data class Failed(val text: String, val failure: SearchFailure) : SearchPhase
}

/** „Type on phone“ (0.8-pilot): QR ekran preko E1. */
sealed interface PhoneInputUi {
    /** Server radi: QR i adresa [url], odbrojavanje [secondsLeft]. */
    data class Showing(val url: String, val secondsLeft: Int) : PhoneInputUi

    /** TV nema LAN adresu (ili server nije mogao da krene): samo poruka i Close. */
    data object Unavailable : PhoneInputUi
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
    /** Otvoren QR ekran „Type on phone“; null kad je zatvoren. */
    val phone: PhoneInputUi? = null,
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
    /** „Type on phone“ (Boby #229); null u testovima koji ga ne koriste. */
    private val phoneInput: PhoneInputPort? = null,
    /** Priča 2.8: SimilarFinder.find (Claude kroz GuardedClaude/SpendGuard + TMDB); null = bez reda „Similar“. */
    private val findSimilar: (suspend (List<TitleCard>) -> SimilarFinder.Outcome)? = null,
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var nextQueryId = 1L
    private var running: Job? = null
    /** Id upita čija stanja se još prihvataju; [cancel] ga briše, pa zakasnelo stanje ne vraća rezultate (#194). */
    private var activeQueryId: Long? = null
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
        // N2 (pregled 2.8): izmena upita prekida traženje „Similar“; poruka ostaje bez reda „Looking…“.
        val waiting = _state.value.phase as? SearchPhase.NothingStreaming
        if (waiting?.similar == SimilarStatus.LOADING) {
            running?.cancel()
            running = null
            activeQueryId = null
            _state.update { it.copy(phase = waiting.copy(similar = SimilarStatus.NOT_ASKED)) }
        }
        _state.update { it.copy(query = clipped) }
        // Živa pretraga: posle 3 slova i 300 ms (AD-3); fokus ostaje u polju.
        if (clipped.trim().length < LIVE_MIN_CHARS) return
        running?.cancel()
        val query = Query(nextQueryId++, clipped.trim())
        activeQueryId = query.id
        running = scope.launch {
            delay(LIVE_DEBOUNCE_MS)
            // M1 (#250): neočekivan izuzetak adaptera ne ruši aplikaciju; živa pretraga ga samo preskače.
            runLive(query).catch { e -> if (e is CancellationException) throw e }.collect { qs ->
                if (qs.queryId != query.id || activeQueryId != query.id) return@collect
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
        activeQueryId = query.id
        last = null
        _state.update { it.copy(phase = SearchPhase.Loading(text), showAll = false) }
        running = scope.launch {
            // M1 (#250): izuzetak iz toka (AD-10: ne bi smeo da izađe iz adaptera) daje Failed, ne pad procesa.
            // Poruka izuzetka se ne čita ni ne loguje (može da nosi ključ).
            runQuery(query).catch { e ->
                if (e is CancellationException) throw e
                _state.update { it.copy(phase = SearchPhase.Failed(text, SearchFailure.TMDB_DOWN)) }
            }.collect { qs ->
                if (qs.queryId != query.id || activeQueryId != query.id) return@collect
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
            // Priča 2.8: upit je gotov, a ništa se ne gleda u regionu -> „Similar, streaming in <zemlja>“.
            val nothing = _state.value.phase as? SearchPhase.NothingStreaming ?: return@launch
            val qs = last?.second ?: return@launch
            if (activeQueryId != query.id) return@launch
            lookSimilar(query.id, nothing, (qs.titles + qs.suggestions.map { it.card }).distinctBy { it.ref })
        }
    }

    /**
     * Priča 2.8, E2 „Find something similar“: naslov bez usluge u regionu postaje upit na E1 (tekst u traci = naziv),
     * poruka where_nothing_streaming i isti red „Similar“. „Show all results“ tada pokazuje sam taj naslov.
     */
    fun similarTo(card: TitleCard) {
        running?.cancel()
        val query = Query(nextQueryId++, card.title)
        activeQueryId = query.id
        last = card.title to QueryState(
            queryId = query.id,
            titles = listOf(card),
            suggestions = emptyList(),
            claude = ClaudeStatus.NotAsked,
            tmdbDone = true,
            availability = mapOf(card.ref to Availability.NONE),
        )
        val nothing = SearchPhase.NothingStreaming(card.title, null)
        _state.update { it.copy(query = card.title.take(MAX_QUERY), phase = nothing, showAll = false, focusFirstResult = false) }
        running = scope.launch { lookSimilar(query.id, nothing, listOf(card)) }
    }

    private suspend fun lookSimilar(queryId: Long, nothing: SearchPhase.NothingStreaming, originals: List<TitleCard>) {
        val find = findSimilar ?: return
        if (originals.isEmpty()) return
        // N1 (pregled 2.8): glavni upit je već video da Claude ne radi -> ne trošimo limit tokom ispada Anthropic-a.
        if (nothing.notice == SearchNotice.CLAUDE_DOWN) {
            _state.update { it.copy(phase = nothing.copy(similar = SimilarStatus.FAILED)) }
            return
        }
        _state.update { it.copy(phase = nothing.copy(similar = SimilarStatus.LOADING)) }
        // Kao M1 (#250): neočekivan izuzetak ne ruši aplikaciju; poruka izuzetka se ne čita (može da nosi ključ).
        val outcome = try {
            find(originals)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            SimilarFinder.Outcome.Unavailable(AppError.BadResponse(Backend.ANTHROPIC))
        }
        // M1 (pregled 2.8): kasni ishod ne prepisuje „Show all results“, novi upit ni prekid (stanje više nije LOADING).
        val cur = _state.value
        if (activeQueryId != queryId || cur.showAll || (cur.phase as? SearchPhase.NothingStreaming)?.similar != SimilarStatus.LOADING) return
        val phase: SearchPhase = when (outcome) {
            is SimilarFinder.Outcome.Found -> if (outcome.suggestions.isEmpty()) {
                nothing.copy(similar = SimilarStatus.NONE)
            } else {
                SearchPhase.Results(
                    text = nothing.text,
                    titles = emptyList(),
                    suggestions = outcome.suggestions,
                    claudePending = false,
                    notice = nothing.notice,
                    availability = outcome.availability,
                    hiddenCount = originals.size,
                    similar = true,
                )
            }
            is SimilarFinder.Outcome.Unavailable -> nothing.copy(similar = similarStatusFor(outcome.error))
        }
        _state.update { s ->
            if (phase is SearchPhase.Results) {
                s.copy(phase = phase, resultsSeq = s.resultsSeq + 1, focusFirstResult = true)
            } else {
                s.copy(phase = phase)
            }
        }
    }

    private var phoneSession: PhoneInputSession? = null
    private var phoneTicker: Job? = null

    /** Raste sa svakim otvaranjem i zatvaranjem: povratni poziv stare sesije se odbacuje. */
    private var phoneGen = 0L

    /**
     * „Type on phone“: pokreće jednokratni server i prikazuje QR. Upit sa telefona ide u traku i odmah u pretragu
     * (TMDB + Claude), QR se zatvara. Odbrojavanje zatvara QR kad server istekne (najviše 120 s).
     */
    fun openPhoneInput() {
        dismissPhoneInput()
        val gen = phoneGen
        val session = phoneInput?.open(
            onQuery = { text -> scope.launch { if (gen == phoneGen) phoneQuery(text) } },
            onClosed = { scope.launch { if (gen == phoneGen) dismissPhoneInput() } },
        )
        if (session == null) {
            _state.update { it.copy(phone = PhoneInputUi.Unavailable) }
            return
        }
        phoneSession = session
        _state.update { it.copy(phone = PhoneInputUi.Showing(session.url, secondsLeft(session))) }
        phoneTicker = scope.launch {
            while (true) {
                delay(TICK_MS)
                val left = secondsLeft(session)
                if (left <= 0) {
                    dismissPhoneInput()
                    break
                }
                _state.update { s -> (s.phone as? PhoneInputUi.Showing)?.let { s.copy(phone = it.copy(secondsLeft = left)) } ?: s }
            }
        }
    }

    /** Close, Back ili kraj sesije: server staje, token više ne važi. */
    fun dismissPhoneInput() {
        phoneGen++
        val ticker = phoneTicker
        phoneTicker = null
        phoneSession?.close()
        phoneSession = null
        _state.update { it.copy(phone = null) }
        ticker?.cancel()
    }

    private fun phoneQuery(text: String) {
        dismissPhoneInput()
        _state.update { it.copy(query = text.take(MAX_QUERY)) }
        submit()
    }

    override fun onCleared() {
        dismissPhoneInput()
        super.onCleared()
    }

    /** „Show all results“ (#202): isti upit, bez filtera po regionu; fokus ide na prvi rezultat. */
    fun showAll() {
        val (text, qs) = last ?: return
        // M1 (pregled 2.8): „Show all“ dok se traži „Similar“ prekida to traženje.
        if (isWaiting(_state.value.phase)) {
            running?.cancel()
            running = null
        }
        val phase = reduce(text, qs, showAll = true)
        _state.update { s ->
            s.copy(phase = phase, showAll = true, resultsSeq = s.resultsSeq + 1, focusFirstResult = phase is SearchPhase.Results)
        }
    }

    fun firstResultFocused() {
        _state.update { it.copy(focusFirstResult = false) }
    }

    /**
     * Back u čekanju prekida zahtev; upit ostaje u traci (EXPERIENCE.md, Čekanje; #194, priča 2.5).
     * Otkazivanje korutine zatvara OkHttp poziv; Claude rezervacija se knjiži u GuardedClaude (finally, NonCancellable).
     */
    fun cancel() {
        val phase = _state.value.phase
        activeQueryId = null
        running?.cancel()
        running = null
        // Priča 2.8: Back dok se traži „Similar“ prekida samo to traženje; poruka i „Show all results“ ostaju.
        if (phase is SearchPhase.NothingStreaming && phase.similar == SimilarStatus.LOADING) {
            _state.update { it.copy(phase = phase.copy(similar = SimilarStatus.NOT_ASKED), focusFirstResult = false) }
            return
        }
        last = null
        _state.update { it.copy(phase = SearchPhase.Idle, focusFirstResult = false) }
    }

    companion object {
        const val MAX_QUERY = Query.MAX_LENGTH
        const val LIVE_MIN_CHARS = 3
        const val LIVE_DEBOUNCE_MS = 300L
        const val TICK_MS = 1_000L

        fun secondsLeft(session: PhoneInputSession): Int = ((session.remainingMs() + 999) / 1_000).toInt()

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

        /** Čeka se odgovor (upit ili „Similar“): Back tada prekida zahtev (#194, priča 2.8). */
        fun isWaiting(phase: SearchPhase): Boolean = phase is SearchPhase.Loading ||
            (phase is SearchPhase.NothingStreaming && phase.similar == SimilarStatus.LOADING)

        fun similarStatusFor(error: AppError): SimilarStatus = when (error) {
            AppError.LimitOff -> SimilarStatus.OFF
            AppError.SpendLimitReached -> SimilarStatus.LIMIT
            is AppError.KeyMissing, is AppError.KeyRejected -> SimilarStatus.KEY
            else -> SimilarStatus.FAILED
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
