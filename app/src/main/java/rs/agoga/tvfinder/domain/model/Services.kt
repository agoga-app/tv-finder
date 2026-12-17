package rs.agoga.tvfinder.domain.model

/** Podržane usluge u v1 (AD-6, FR-10). */
enum class ServiceId { NETFLIX, MAX, DISNEY_PLUS }

/** Kako usluga može da otvori naslov (AD-6). */
enum class TitleLinkStrategy {
    /** `https://www.netflix.com/title/<id>?source=30` + extra source="30", ID iz Wikidata P1874 (AD-7). */
    NETFLIX_WIKIDATA_P1874,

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
)

/**
 * Jedina tabela usluga (AD-6). Nazivi paketa se ne pojavljuju nigde drugde u Kotlin kodu;
 * manifest `<queries>` ima tačno ova tri paketa.
 */
object ServiceCatalog {
    val all: List<ServiceInfo> = listOf(
        ServiceInfo(
            id = ServiceId.NETFLIX,
            displayName = "Netflix",
            tmdbProviderIds = setOf(8, 1796),
            androidPackage = "com.netflix.ninja",
            titleLinkStrategy = TitleLinkStrategy.NETFLIX_WIKIDATA_P1874,
            // PROTOTIP (#188): link se pokušava odmah; ActivityNotFound/SecurityException -> NeedsHome.
            // Pun tok: false dok TV provera (SM-2) ne potvrdi.
            titleLinkVerified = true,
        ),
        ServiceInfo(
            id = ServiceId.MAX,
            displayName = "Max",
            tmdbProviderIds = setOf(1899, 384),
            androidPackage = "com.wbd.stream",
            titleLinkStrategy = TitleLinkStrategy.HOME_ONLY,
            titleLinkVerified = false,
        ),
        ServiceInfo(
            id = ServiceId.DISNEY_PLUS,
            displayName = "Disney+",
            tmdbProviderIds = setOf(337),
            androidPackage = "com.disney.disneyplus",
            titleLinkStrategy = TitleLinkStrategy.HOME_ONLY,
            titleLinkVerified = false,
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

    data class Home(override val serviceId: ServiceId, val searchHint: String) : LaunchPlan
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
