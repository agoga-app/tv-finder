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
    /** TMDB `popularity` i `vote_count` (samo za rangiranje rezultata, prototip #200). */
    val popularity: Double = 0.0,
    val voteCount: Int = 0,
    /** TMDB `backdrop_path` (premium v2, #239): slika naslova iza teksta; pun URL pravi [TmdbImages.backdrop]. */
    val backdropPath: String? = null,
)

/** Pružalac iz TMDB `watch/providers` (podaci JustWatch-a, NFR-5). */
data class Provider(val providerId: Int, val name: String, val logoPath: String?)

/**
 * Dostupnost u regionu TV-a (RegionPort, #202): flatrate, rent, buy; [free] i [ads] su besplatno
 * (sa reklamama) gledanje i računaju se kao „streaming“ zajedno sa flatrate (AD-5, FR-6).
 */
data class Availability(
    val flatrate: List<Provider>,
    val rent: List<Provider>,
    val buy: List<Provider>,
    val free: List<Provider> = emptyList(),
    val ads: List<Provider> = emptyList(),
) {
    val isEmpty: Boolean get() = streaming.isEmpty() && rent.isEmpty() && buy.isEmpty()

    /** Gleda se bez kupovine/iznajmljivanja: flatrate, pa free, pa ads (bez duplikata). */
    val streaming: List<Provider> get() = (flatrate + free + ads).distinctBy { it.providerId }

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
    /** Dostupnost u regionu TV-a (RegionPort); ime polja je ostalo iz vremena kad je region bio samo RS. */
    val availabilityRs: Availability,
    /** Wikidata Q-identifikator iz `external_ids.wikidata_id` (npr. "Q1234"). */
    val wikidataId: String?,
)

/** Pune adrese slika; host image.tmdb.org je jedan od četiri dozvoljena (AD-14). */
object TmdbImages {
    const val BASE = "https://image.tmdb.org/t/p/"

    fun poster(path: String?, size: String = "w342"): String? = path?.let { BASE + size + it }

    fun logo(path: String?, size: String = "w92"): String? = path?.let { BASE + size + it }

    /** Slika naslova (v2): `w780` u zaglavlju E1, `w1280` preko celog ekrana E2; veće od w1280 se ne traži. */
    fun backdrop(path: String?, size: String = BACKDROP_MAX): String? = path?.let { BASE + size + it }

    const val BACKDROP_MAX = "w1280"
}
