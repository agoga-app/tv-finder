package rs.agoga.tvfinder.domain.usecase

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.model.ClaudeIntent
import rs.agoga.tvfinder.domain.model.ClaudeRecommendation
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.Query
import rs.agoga.tvfinder.domain.model.QueryState
import rs.agoga.tvfinder.domain.model.Suggestion
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.model.getOrNull
import rs.agoga.tvfinder.domain.port.TmdbPort
import kotlin.math.abs

/**
 * Jedini vlasnik rezultata upita (AD-3). TMDB prvi i odmah; Claude je opcioni sloj sa rokom
 * od 12 s; kad Claude ne radi, ostaje pretraga po naslovu. ViewModel skuplja sa flatMapLatest.
 * Prototip #200/#202: sirovi TMDB rezultati se rangiraju ([TitleRanking]); za svaki naslov i predlog se pre
 * prikaza dohvata dostupnost u regionu TV-a ([providers], najviše [PROVIDER_CONCURRENCY] odjednom; adapter kešira).
 * Otkazivanje upita otkazuje i ta dohvatanja (sve je u channelFlow-u upita).
 */
class QueryRouter(
    private val tmdb: TmdbPort,
    private val claude: suspend (String) -> AppResult<ClaudeAnswer>,
    private val claudeDeadlineMs: Long = CLAUDE_DEADLINE_MS,
    /** Null: bez dostupnosti (i bez filtera po regionu). */
    private val providers: (suspend (TitleRef) -> AppResult<Availability>)? = null,
) {
    constructor(tmdb: TmdbPort, claude: GuardedClaude) :
        this(tmdb, { q: String -> claude.ask(q) }, CLAUDE_DEADLINE_MS, { ref: TitleRef -> tmdb.watchProviders(ref) })

    /** Potvrđen upit: TMDB + Claude. */
    fun run(query: Query): Flow<QueryState> = flow(query, withClaude = true)

    /** Živa pretraga dok se kuca: samo TMDB (AD-3). */
    fun live(query: Query): Flow<QueryState> = flow(query, withClaude = false)

    private fun flow(query: Query, withClaude: Boolean): Flow<QueryState> = channelFlow {
        val raw = QueryText.clip(query.text)
        val cleaned = QueryText.clean(raw)
        val lock = Mutex()
        var rawTitles = emptyList<TitleCard>()
        var claudeTitles = emptyList<TitleCard>()
        var availability = emptyMap<TitleRef, Availability>()
        val permits = Semaphore(PROVIDER_CONCURRENCY)

        suspend fun fetchAvailability(cards: List<TitleCard>) {
            val fetch = providers ?: return
            val known = lock.withLock { availability.keys }
            val missing = cards.map { it.ref }.distinct().filter { it !in known }
            val got = coroutineScope {
                missing.map { ref -> async { permits.withPermit { ref to fetch(ref).getOrNull() } } }.awaitAll()
            }
            lock.withLock { availability = availability + got.mapNotNull { (ref, av) -> av?.let { ref to it } } }
        }
        var state = QueryState(
            queryId = query.id,
            titles = emptyList(),
            suggestions = emptyList(),
            claude = if (withClaude) ClaudeStatus.Pending else ClaudeStatus.NotAsked,
        )

        suspend fun emit(change: (QueryState) -> QueryState) = lock.withLock {
            state = change(state).let {
                it.copy(titles = (claudeTitles + rawTitles).distinctBy { c -> c.ref }, availability = availability)
            }
            send(state)
        }

        send(state)
        if (raw.isBlank()) return@channelFlow

        launch {
            when (val r = tmdb.searchMulti(cleaned)) {
                is AppResult.Ok -> {
                    val ranked = TitleRanking.rank(cleaned, r.value)
                    fetchAvailability(ranked)
                    lock.withLock { rawTitles = ranked }
                    emit { it.copy(tmdbDone = true) }
                }
                is AppResult.Err -> emit { it.copy(tmdbDone = true, tmdbError = r.error) }
            }
        }

        if (withClaude) launch {
            val answer = try {
                withTimeout(claudeDeadlineMs) { claude(raw) }
            } catch (_: TimeoutCancellationException) {
                AppResult.Err(AppError.Timeout(Backend.ANTHROPIC))
            }
            when (answer) {
                is AppResult.Err -> emit { it.copy(claude = ClaudeStatus.Unavailable(answer.error)) }
                is AppResult.Ok -> when (answer.value.intent) {
                    ClaudeIntent.TITLE -> {
                        val hits = resolveQueries(answer.value)
                        fetchAvailability(hits)
                        lock.withLock { claudeTitles = hits }
                        emit { it.copy(claude = ClaudeStatus.Done) }
                    }
                    ClaudeIntent.RECOMMEND -> {
                        val suggestions = resolveRecommendations(answer.value.recommendations)
                        fetchAvailability(suggestions.map { it.card })
                        emit { it.copy(suggestions = suggestions, claude = ClaudeStatus.Done) }
                    }
                    ClaudeIntent.UNCLEAR -> emit { it.copy(claude = ClaudeStatus.Done) }
                }
            }
        }
    }

    private suspend fun resolveQueries(answer: ClaudeAnswer): List<TitleCard> = coroutineScope {
        answer.searchQueries.filter { it.query.isNotBlank() }.take(MAX_QUERIES).map { q ->
            async { tmdb.search(q.query, q.mediaType, q.year).okOrEmpty().take(HITS_PER_QUERY) }
        }.awaitAll().flatten()
    }

    private suspend fun resolveRecommendations(recs: List<ClaudeRecommendation>): List<Suggestion> = coroutineScope {
        recs.filter { it.title.isNotBlank() }.take(MAX_RECOMMENDATIONS).map { rec ->
            async { resolve(rec)?.let { Suggestion(it, rec.reason.trim().take(MAX_REASON)) } }
        }.awaitAll().filterNotNull().distinctBy { it.card.ref }
    }

    private suspend fun resolve(rec: ClaudeRecommendation): TitleCard? = resolveRecommendation(tmdb, rec)

    private fun AppResult<List<TitleCard>>.okOrEmpty() = (this as? AppResult.Ok)?.value ?: emptyList()

    companion object {
        const val CLAUDE_DEADLINE_MS = 12_000L
        const val MAX_QUERIES = 3
        const val HITS_PER_QUERY = 3
        const val MAX_RECOMMENDATIONS = 6
        const val MAX_REASON = 200
        const val PROVIDER_CONCURRENCY = 6
    }
}

/** Naziv + godina ±1 + tip (AD-2); bez pogotka se izostavlja (FR-4). Deli ga i [SimilarFinder] (priča 2.8). */
internal suspend fun resolveRecommendation(tmdb: TmdbPort, rec: ClaudeRecommendation): TitleCard? {
    val names = listOf(rec.originalTitle, rec.title).filter { it.isNotBlank() }.distinct()
    for (name in names) {
        val hits = (tmdb.search(name, rec.mediaType, null) as? AppResult.Ok)?.value ?: emptyList()
        val match = hits.firstOrNull { c ->
            c.ref.mediaType == rec.mediaType &&
                (rec.year == null || c.year == null || abs(c.year - rec.year) <= 1)
        }
        if (match != null) return match
    }
    return null
}
