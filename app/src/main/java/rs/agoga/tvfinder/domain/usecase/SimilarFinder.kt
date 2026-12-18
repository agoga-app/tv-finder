package rs.agoga.tvfinder.domain.usecase

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.Suggestion
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.model.getOrNull
import rs.agoga.tvfinder.domain.port.SimilarPort
import rs.agoga.tvfinder.domain.port.TmdbPort

/**
 * Priča 2.8 „Slično i dostupno“: kad nijedan traženi naslov ne ide na strimingu u regionu TV-a, Claude (kroz
 * GuardedClaude/SpendGuard) predlaže slične; svaki predlog se razrešava u TMDB naslov, pa se zadržavaju SAMO oni za
 * koje TMDB watch/providers za region kaže flatrate na usluzi iz kataloga ([streamsOnSupported]).
 * Najviše [MAX_RESULTS], bez duplikata i bez originala. TMDB pozivi idu najviše [CONCURRENCY] odjednom; watch/providers
 * je isti keširani poziv kao za kartice pretrage. Otkazivanje pozivaoca otkazuje sve.
 */
class SimilarFinder(
    private val tmdb: TmdbPort,
    private val claude: suspend (String) -> AppResult<ClaudeAnswer>,
    private val providers: suspend (TitleRef) -> AppResult<Availability> = { tmdb.watchProviders(it) },
    private val claudeDeadlineMs: Long = QueryRouter.CLAUDE_DEADLINE_MS,
) {
    constructor(tmdb: TmdbPort, guarded: GuardedClaude, port: SimilarPort) :
        this(tmdb, { seed: String -> guarded.similar(port, seed) })

    sealed interface Outcome {
        /** [suggestions] može biti prazno (Claude nije našao ništa što se gleda u regionu). */
        data class Found(val suggestions: List<Suggestion>, val availability: Map<TitleRef, Availability>) : Outcome

        /** Claude nije pozvan (LimitOff, SpendLimitReached, KeyMissing) ili nije odgovorio (greška, rok). */
        data class Unavailable(val error: AppError) : Outcome
    }

    suspend fun find(originals: List<TitleCard>): Outcome {
        if (originals.isEmpty()) return Outcome.Found(emptyList(), emptyMap())
        val seed = seedText(originals)
        val answer = try {
            withTimeout(claudeDeadlineMs) { claude(seed) }
        } catch (_: TimeoutCancellationException) {
            AppResult.Err(AppError.Timeout(Backend.ANTHROPIC))
        }
        val recs = when (answer) {
            is AppResult.Err -> return Outcome.Unavailable(answer.error)
            is AppResult.Ok -> answer.value.recommendations.filter { it.title.isNotBlank() }.take(MAX_CANDIDATES)
        }
        val exclude = originals.map { it.ref }.toSet()
        val permits = Semaphore(CONCURRENCY)
        val candidates = coroutineScope {
            recs.map { rec ->
                async { permits.withPermit { resolveRecommendation(tmdb, rec) }?.let { Suggestion(it, rec.reason.trim().take(QueryRouter.MAX_REASON)) } }
            }.awaitAll()
        }.filterNotNull().filter { it.card.ref !in exclude }.distinctBy { it.card.ref }
        val availability = coroutineScope {
            candidates.map { s -> async { permits.withPermit { s.card.ref to providers(s.card.ref).getOrNull() } } }.awaitAll()
        }.mapNotNull { (ref, av) -> av?.let { ref to it } }.toMap()
        val kept = candidates.filter { streamsOnSupported(availability[it.card.ref]) }.take(MAX_RESULTS)
        val keptRefs = kept.map { it.card.ref }.toSet()
        return Outcome.Found(kept, availability.filterKeys { it in keptRefs })
    }

    companion object {
        const val MAX_RESULTS = 8
        const val MAX_CANDIDATES = 12
        const val CONCURRENCY = 4
        const val MAX_SEEDS = 3
        private const val SEED_TITLE_MAX = 100

        /** Korisnička poruka: do [MAX_SEEDS] traženih naslova, svaki u jednom redu, skraćen (podaci, ne uputstva). */
        fun seedText(originals: List<TitleCard>): String =
            originals.distinctBy { it.ref }.take(MAX_SEEDS).joinToString(separator = "\n", prefix = "Searched titles:\n") { c ->
                val title = c.title.oneLine()
                val original = c.originalTitle.oneLine().takeIf { it.isNotEmpty() && !it.equals(title, ignoreCase = true) }
                val details = listOfNotNull(c.year?.toString(), c.ref.mediaType.tmdbPath, original?.let { "original title: $it" })
                "- $title (${details.joinToString("; ")})"
            }

        private fun String.oneLine(): String = replace(Regex("\\s+"), " ").trim().take(SEED_TITLE_MAX)

        /** Flatrate u regionu na usluzi iz kataloga (Netflix, Max, Disney+, Prime Video, Apple TV). Nepoznato = ne. */
        fun streamsOnSupported(av: Availability?): Boolean =
            av != null && av.flatrate.any { ServiceCatalog.byProviderId(it.providerId) != null }
    }
}
