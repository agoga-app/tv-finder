package rs.agoga.tvfinder.data.tmdb

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.net.await
import rs.agoga.tvfinder.data.net.httpError
import rs.agoga.tvfinder.data.net.ioError
import rs.agoga.tvfinder.data.tmdb.dto.DetailsDto
import rs.agoga.tvfinder.data.tmdb.dto.ProviderDto
import rs.agoga.tvfinder.data.tmdb.dto.ResultDto
import rs.agoga.tvfinder.data.tmdb.dto.SearchResponse
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.TmdbPort
import java.io.IOException

/**
 * TMDB v3 sa v4 Bearer tokenom (AD-5, ODLUKE §4). 401/403 -> KeyStorePort.markRejected(TMDB).
 * Keš detalja u memoriji, LRU 50 (spine, Keš).
 */
class TmdbClient(
    private val http: OkHttpClient,
    private val keys: KeyStorePort,
    baseUrl: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : TmdbPort {
    private val base: HttpUrl = baseUrl.toHttpUrl()

    private val cache = object : LinkedHashMap<TitleRef, TitleDetails>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TitleRef, TitleDetails>?) = size > CACHE_SIZE
    }

    override suspend fun searchMulti(query: String): AppResult<List<TitleCard>> =
        get(SearchResponse.serializer(), "search/multi", "query" to query, "include_adult" to "false")
            .mapOk { r -> r.results.mapNotNull { toCard(it, MediaType.fromTmdb(it.mediaType)) } }

    override suspend fun search(query: String, mediaType: MediaType?, year: Int?): AppResult<List<TitleCard>> {
        if (mediaType == null) return searchMulti(query)
        val yearParam = if (mediaType == MediaType.MOVIE) "year" else "first_air_date_year"
        return get(
            SearchResponse.serializer(), "search/${mediaType.tmdbPath}",
            "query" to query, "include_adult" to "false", yearParam to year?.toString(),
        ).mapOk { r -> r.results.mapNotNull { toCard(it, mediaType) } }
    }

    override suspend fun details(ref: TitleRef): AppResult<TitleDetails> {
        synchronized(cache) { cache[ref] }?.let { return AppResult.Ok(it) }
        val r = get(
            DetailsDto.serializer(), "${ref.mediaType.tmdbPath}/${ref.tmdbId}",
            "append_to_response" to "watch/providers,external_ids,translations",
        ).mapOk { toDetails(it, ref) }
        if (r is AppResult.Ok) synchronized(cache) { cache[ref] = r.value }
        return r
    }

    private suspend fun <T> get(
        strategy: DeserializationStrategy<T>,
        path: String,
        vararg params: Pair<String, String?>,
    ): AppResult<T> {
        val token = keys.read(KeyKind.TMDB) ?: return AppResult.Err(AppError.KeyMissing(Backend.TMDB))
        val url = base.newBuilder().addPathSegments(path).apply {
            addQueryParameter("language", "en-US")
            params.forEach { (k, v) -> if (v != null) addQueryParameter(k, v) }
        }.build()
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        return withContext(io) {
            try {
                http.newCall(request).await().use { resp ->
                    if (!resp.isSuccessful) {
                        if (resp.code == 401 || resp.code == 403) keys.markRejected(KeyKind.TMDB)
                        return@use AppResult.Err(httpError(resp.code, Backend.TMDB))
                    }
                    try {
                        AppResult.Ok(Http.json.decodeFromString(strategy, resp.body.string()))
                    } catch (_: SerializationException) {
                        AppResult.Err(AppError.BadResponse(Backend.TMDB))
                    } catch (_: IllegalArgumentException) {
                        AppResult.Err(AppError.BadResponse(Backend.TMDB))
                    }
                }
            } catch (e: IOException) {
                AppResult.Err(ioError(e, Backend.TMDB))
            }
        }
    }

    companion object {
        const val CACHE_SIZE = 50
        const val REGION = "RS"

        fun year(date: String?): Int? = date?.takeIf { it.length >= 4 }?.substring(0, 4)?.toIntOrNull()

        fun toCard(dto: ResultDto, type: MediaType?): TitleCard? {
            type ?: return null
            val title = (dto.title ?: dto.name)?.takeIf { it.isNotBlank() } ?: return null
            return TitleCard(
                ref = TitleRef(type, dto.id),
                title = title,
                originalTitle = dto.originalTitle ?: dto.originalName ?: title,
                year = year(dto.releaseDate ?: dto.firstAirDate),
                overview = dto.overview.orEmpty(),
                posterPath = dto.posterPath?.takeIf { it.isNotBlank() },
            )
        }

        fun toDetails(dto: DetailsDto, ref: TitleRef): TitleDetails {
            val title = dto.title ?: dto.name ?: ""
            val rs = dto.watchProviders?.results?.get(REGION)
            fun List<ProviderDto>.map() = map { Provider(it.providerId, it.providerName, it.logoPath) }
            val sr = dto.translations?.translations
                ?.firstOrNull { it.language == "sr" }?.data
                ?.let { it.title ?: it.name }?.takeIf { it.isNotBlank() }
            return TitleDetails(
                card = TitleCard(
                    ref = ref,
                    title = title,
                    originalTitle = dto.originalTitle ?: dto.originalName ?: title,
                    year = year(dto.releaseDate ?: dto.firstAirDate),
                    overview = dto.overview.orEmpty(),
                    posterPath = dto.posterPath?.takeIf { it.isNotBlank() },
                ),
                serbianTitle = sr,
                numberOfSeasons = if (ref.mediaType == MediaType.TV) dto.numberOfSeasons else null,
                availabilityRs = rs?.let { Availability(it.flatrate.map(), it.rent.map(), it.buy.map()) }
                    ?: Availability.NONE,
                wikidataId = dto.externalIds?.wikidataId?.takeIf { it.isNotBlank() },
            )
        }
    }
}

private inline fun <T, R> AppResult<T>.mapOk(f: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Ok -> AppResult.Ok(f(value))
    is AppResult.Err -> this
}
