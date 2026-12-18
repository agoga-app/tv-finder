package rs.agoga.tvfinder.domain.model

/** Podržane usluge u v1 (AD-6, FR-10). */
enum class ServiceId { NETFLIX, MAX, DISNEY_PLUS, PRIME_VIDEO, APPLE_TV }

/** Kako usluga može da otvori naslov (AD-6). */
enum class TitleLinkStrategy {
    /** `https://www.netflix.com/title/<id>?source=30` + extra source="30", ID iz Wikidata P1874 (AD-7). */
    NETFLIX_WIKIDATA_P1874,

    /** `https://play.max.com/<P8298>` (#200, item 6; na TV-u #223) (movie/… ili show/…), ID iz Wikidata P8298. */
    MAX_WIKIDATA_P8298,

    /**
     * Apple TV (prosirenje-usluga.md §2.2, §3): `https://tv.apple.com/show/<P9751>` za seriju ili
     * `https://tv.apple.com/movie/<P9586>` za film (Wikidata formatter). ID oblika `umc.cmc.…`.
     */
    APPLE_WIKIDATA_P9751_P9586,

    /** Samo početni ekran usluge. */
    HOME_ONLY,
}

data class ServiceInfo(
    val id: ServiceId,
    val displayName: String,
    /** Skup TMDB provider_id (varijante, npr. Netflix sa reklamama). */
    val tmdbProviderIds: Set<Int>,
    val androidPackage: String,
    val titleLinkStrategy: TitleLinkStrategy,
    val titleLinkVerified: Boolean,
    /**
     * Prototip (#200, item 6): VIEW adresa koja otvara ekran pretrage usluge umesto početnog ekrana
     * (naziv se dodaje URL-kodiran). Null: samo launch namera (početni ekran).
     */
    val searchUrlPrefix: String? = null,
)

/**
 * Jedina tabela usluga (AD-6). Nazivi paketa se ne pojavljuju nigde drugde u Kotlin kodu;
 * manifest `<queries>` ima tačno ove pakete (ServiceCatalogTest).
 */
object ServiceCatalog {
    val all: List<ServiceInfo> = listOf(
        ServiceInfo(
            id = ServiceId.NETFLIX,
            displayName = "Netflix",
            tmdbProviderIds = setOf(8, 1796),
            androidPackage = "com.netflix.ninja",
            titleLinkStrategy = TitleLinkStrategy.NETFLIX_WIKIDATA_P1874,
            // Link na naslov potvrđen na TV-u (#221); ActivityNotFound/SecurityException -> NeedsHome.
            titleLinkVerified = true,
        ),
        ServiceInfo(
            id = ServiceId.MAX,
            displayName = "Max",
            tmdbProviderIds = setOf(1899, 384),
            androidPackage = "com.wbd.stream",
            titleLinkStrategy = TitleLinkStrategy.MAX_WIKIDATA_P8298,
            // Link na naslov potvrđen na TV-u (#223); neuspeh -> E3 -> ekran pretrage u Max-u.
            titleLinkVerified = true,
            // Boby, adb na TV-u (#200): com.wbd.stream prima VIEW https://play.max.com/* i /search otvara pretragu.
            searchUrlPrefix = "https://play.max.com/search?q=",
        ),
        ServiceInfo(
            id = ServiceId.DISNEY_PLUS,
            displayName = "Disney+",
            tmdbProviderIds = setOf(337),
            androidPackage = "com.disney.disneyplus",
            titleLinkStrategy = TitleLinkStrategy.HOME_ONLY,
            titleLinkVerified = false,
        ),
        // prosirenje-usluga.md §2.1 i §3 (Winston): 9 i 119 su „Amazon Prime Video“ (zavisi od regiona), 2100 sa
        // reklamama; 10 (Amazon Video, kupovina) nije pretplata. Za sada samo početni ekran: GTI (P14462) slabo
        // pokriva naslove, a link na naslov još nije proveren na TV-u (§6 P2).
        ServiceInfo(
            id = ServiceId.PRIME_VIDEO,
            displayName = "Prime Video",
            tmdbProviderIds = setOf(9, 119, 2100),
            androidPackage = "com.amazon.amazonvideo.livingroom",
            titleLinkStrategy = TitleLinkStrategy.HOME_ONLY,
            titleLinkVerified = false,
        ),
        // §2.2 i §3: 350 je Apple TV (ranije Apple TV+); 2 je Apple TV Store (kupovina) i nije pretplata, pa ga nema.
        // Link na naslov po Bobyjevom zadatku (#268); ako ga TV ne primi (ActivityNotFound) -> E3 -> početni ekran.
        // [TV] §6 P3: ako aplikacija primi adresu, a ne otvori naslov, ovde staviti titleLinkVerified = false.
        ServiceInfo(
            id = ServiceId.APPLE_TV,
            displayName = "Apple TV",
            tmdbProviderIds = setOf(350),
            androidPackage = "com.apple.atve.androidtv.appletv",
            titleLinkStrategy = TitleLinkStrategy.APPLE_WIKIDATA_P9751_P9586,
            titleLinkVerified = true,
        ),
    )

    operator fun get(id: ServiceId): ServiceInfo = all.first { it.id == id }

    fun byProviderId(providerId: Int): ServiceInfo? = all.firstOrNull { providerId in it.tmdbProviderIds }
}

/** Plan pokretanja, poznat pre prikaza dugmeta (AD-7). */
sealed interface LaunchPlan {
    val serviceId: ServiceId

    data class TitleLink(
        override val serviceId: ServiceId,
        val uri: String,
        val extras: Map<String, String>,
    ) : LaunchPlan

    /** [searchUri]: ako nije null, launcher prvo proba VIEW ka ekranu pretrage usluge, pa početni ekran. */
    data class Home(override val serviceId: ServiceId, val searchHint: String, val searchUri: String? = null) : LaunchPlan
}

/** Ishod pritiska na dugme (AD-7). */
sealed interface LaunchOutcome {
    data object OpenedTitle : LaunchOutcome
    data object OpenedHome : LaunchOutcome

    /** TitleLink nije prošao (ActivityNotFound/Security); UI prikazuje „Search in app“ i zove launch(Home). */
    data object NeedsHome : LaunchOutcome

    /** Paketa ili launch namere više nema; ništa nije otvoreno. */
    data object ServiceUnavailable : LaunchOutcome
}
