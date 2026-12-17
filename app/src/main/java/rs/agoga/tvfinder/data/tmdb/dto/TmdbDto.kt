package rs.agoga.tvfinder.data.tmdb.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SearchResponse(val results: List<ResultDto> = emptyList())

/** Zajedničko za film i seriju (title/name, release_date/first_air_date). */
@Serializable
data class ResultDto(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val popularity: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
)

/** `{movie|tv}/{id}/watch/providers` (prototip #200). */
@Serializable
data class WatchProvidersOnlyDto(val results: Map<String, RegionProvidersDto> = emptyMap())

@Serializable
data class DetailsDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("watch/providers") val watchProviders: WatchProvidersDto? = null,
    @SerialName("external_ids") val externalIds: ExternalIdsDto? = null,
    val translations: TranslationsDto? = null,
)

@Serializable
data class WatchProvidersDto(val results: Map<String, RegionProvidersDto> = emptyMap())

@Serializable
data class RegionProvidersDto(
    val flatrate: List<ProviderDto> = emptyList(),
    val rent: List<ProviderDto> = emptyList(),
    val buy: List<ProviderDto> = emptyList(),
    val free: List<ProviderDto> = emptyList(),
    val ads: List<ProviderDto> = emptyList(),
)

@Serializable
data class ProviderDto(
    @SerialName("provider_id") val providerId: Int,
    @SerialName("provider_name") val providerName: String = "",
    @SerialName("logo_path") val logoPath: String? = null,
)

@Serializable
data class ExternalIdsDto(@SerialName("wikidata_id") val wikidataId: String? = null)

@Serializable
data class TranslationsDto(val translations: List<TranslationDto> = emptyList())

@Serializable
data class TranslationDto(
    @SerialName("iso_639_1") val language: String? = null,
    val data: TranslationDataDto? = null,
)

@Serializable
data class TranslationDataDto(val title: String? = null, val name: String? = null)
