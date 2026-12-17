package rs.agoga.tvfinder.domain.model

/** Vrsta naslova u TMDB-u (AD-5). */
enum class MediaType(val tmdbPath: String) {
    MOVIE("movie"),
    TV("tv");

    companion object {
        fun fromTmdb(value: String?): MediaType? = entries.firstOrNull { it.tmdbPath == value }
    }
}

/** Identitet naslova (AD-5): nikad naziv kao ključ. */
data class TitleRef(val mediaType: MediaType, val tmdbId: Int)

/**
 * Kartica naslova iz pretrage (FR-1). [posterPath] je TMDB putanja (npr. "/abc.jpg");
 * pun URL pravi [TmdbImages.poster].
 */
data class TitleCard(
    val ref: TitleRef,
    val title: String,
    val originalTitle: String,
    val year: Int?,
    val overview: String,
    val posterPath: String?,
)

/** Pružalac iz TMDB `watch/providers` (podaci JustWatch-a, NFR-5). */
data class Provider(val providerId: Int, val name: String, val logoPath: String?)

/** Dostupnost u regionu RS: tri grupe redom flatrate, rent, buy (AD-5, FR-6). */
data class Availability(
    val flatrate: List<Provider>,
    val rent: List<Provider>,
    val buy: List<Provider>,
) {
    val isEmpty: Boolean get() = flatrate.isEmpty() && rent.isEmpty() && buy.isEmpty()

    companion object {
        val NONE = Availability(emptyList(), emptyList(), emptyList())
    }
}

/** Detalji naslova iz jednog TMDB poziva (AD-5, priča 4.1). */
data class TitleDetails(
    val card: TitleCard,
    /** Naziv za Srbiju iz `translations` (`sr`), ako postoji. */
    val serbianTitle: String?,
    val numberOfSeasons: Int?,
    val availabilityRs: Availability,
    /** Wikidata Q-identifikator iz `external_ids.wikidata_id` (npr. "Q1234"). */
    val wikidataId: String?,
)

/** Pune adrese slika; host image.tmdb.org je jedan od četiri dozvoljena (AD-14). */
object TmdbImages {
    const val BASE = "https://image.tmdb.org/t/p/"

    fun poster(path: String?, size: String = "w342"): String? = path?.let { BASE + size + it }

    fun logo(path: String?, size: String = "w92"): String? = path?.let { BASE + size + it }
}
