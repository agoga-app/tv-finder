package rs.agoga.tvfinder.domain.port

import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef

/**
 * TMDB je jedini izvor naslova i dostupnosti (AD-5). Adapter `data/tmdb` (Bearer v4 token,
 * api.themoviedb.org/3). 401/403 -> KeyStorePort.markRejected(TMDB) i KeyRejected(TMDB).
 */
interface TmdbPort {
    /** `search/multi`, samo movie i tv; tekst je već skraćen i očišćen. */
    suspend fun searchMulti(query: String): AppResult<List<TitleCard>>

    /** `search/movie` ili `search/tv` (null = multi), opcionalno sa godinom; za razrešavanje Claude-ovih stavki. */
    suspend fun search(query: String, mediaType: MediaType?, year: Int?): AppResult<List<TitleCard>>

    /** Jedan poziv sa `append_to_response=watch/providers,external_ids,translations`; region RS. */
    suspend fun details(ref: TitleRef): AppResult<TitleDetails>

    /**
     * Samo `{movie|tv}/{id}/watch/providers`, region TV-a (prototip #200, #202): značke na karticama rezultata.
     * Adapter kešira u memoriji; kartica ga traži tek kad se vidi.
     */
    suspend fun watchProviders(ref: TitleRef): AppResult<Availability>
}

/** Ime koje koristi plan prototipa (#188); isto što i [TmdbPort]. */
typealias TitleSearchPort = TmdbPort
