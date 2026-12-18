package rs.agoga.tvfinder.domain.usecase

import kotlinx.coroutines.withTimeoutOrNull
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleLinkStrategy
import rs.agoga.tvfinder.domain.port.AppleIdPort
import rs.agoga.tvfinder.domain.port.MaxIdPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import java.net.URLEncoder

/** Jedino mesto koje mapira TMDB provider_id u ServiceId (AD-5, AD-6). */
object AvailabilityResolver {
    data class Resolved(
        /** Usluge iz kataloga u pretplati (ili free/ads) u regionu TV-a, redom kataloga (Netflix -> Max -> Disney+ -> Prime Video -> Apple TV). */
        val subscription: List<ServiceId>,
        /** Ostali pružaoci u pretplati koji nisu u katalogu (bez dugmeta, FR-10). */
        val otherSubscription: List<Provider>,
        val rent: List<Provider>,
        val buy: List<Provider>,
        val notAvailableInRegion: Boolean,
    )

    fun resolve(av: Availability): Resolved {
        val inCatalog = av.streaming.mapNotNull { ServiceCatalog.byProviderId(it.providerId)?.id }.toSet()
        return Resolved(
            subscription = ServiceCatalog.all.map { it.id }.filter { it in inCatalog },
            otherSubscription = av.streaming.filter { ServiceCatalog.byProviderId(it.providerId) == null },
            rent = av.rent,
            buy = av.buy,
            notAvailableInRegion = av.isEmpty,
        )
    }
}

/** Plan pokretanja pre prikaza dugmeta (AD-7). */
class LaunchPlanner(
    private val netflixIds: NetflixIdPort,
    /** #202 item 8: 2 s je bilo malo za prvu TLS vezu ka Wikidata na TV-u; plan je ispadao Home. */
    private val wikidataDeadlineMs: Long = SCREEN_DEADLINE_MS,
    private val maxIds: MaxIdPort? = null,
    /** Apple TV ID (P9751/P9586, prosirenje-usluga.md §2.2); null: Apple TV uvek ide na početni ekran. */
    private val appleIds: AppleIdPort? = null,
) {
    /** Planovi za usluge koje su u pretplati u RS i instalirane, redom iz kataloga. */
    suspend fun plans(details: TitleDetails, installed: Set<ServiceId>): List<LaunchPlan> =
        AvailabilityResolver.resolve(details.availability).subscription
            .filter { it in installed }
            .map { plan(it, details) }

    /** Usluga ume da otvori baš naslov, a naslov ima Wikidata ID: vredi ponovo pitati Wikidata pre E3. */
    fun canLinkTitle(service: ServiceId, details: TitleDetails): Boolean {
        val info = ServiceCatalog[service]
        return info.titleLinkVerified && info.titleLinkStrategy != TitleLinkStrategy.HOME_ONLY && details.wikidataId != null &&
            (info.titleLinkStrategy != TitleLinkStrategy.MAX_WIKIDATA_P8298 || maxIds != null) &&
            (info.titleLinkStrategy != TitleLinkStrategy.APPLE_WIKIDATA_P9751_P9586 || appleIds != null)
    }

    suspend fun plan(service: ServiceId, details: TitleDetails, deadlineMs: Long = wikidataDeadlineMs): LaunchPlan {
        val info = ServiceCatalog[service]
        val home = homePlan(service, details.card.title)
        if (!info.titleLinkVerified) return home
        return when (info.titleLinkStrategy) {
            TitleLinkStrategy.HOME_ONLY -> home
            TitleLinkStrategy.NETFLIX_WIKIDATA_P1874 -> {
                val qid = details.wikidataId ?: return home
                val id = withTimeoutOrNull(deadlineMs) { netflixIds.netflixId(qid) } ?: return home
                netflixTitleLink(id)
            }
            TitleLinkStrategy.MAX_WIKIDATA_P8298 -> {
                val qid = details.wikidataId ?: return home
                val ids = maxIds ?: return home
                val id = withTimeoutOrNull(deadlineMs) { ids.maxId(qid) } ?: return home
                maxTitleLink(id)
            }
            TitleLinkStrategy.APPLE_WIKIDATA_P9751_P9586 -> {
                val qid = details.wikidataId ?: return home
                val ids = appleIds ?: return home
                val series = details.card.ref.mediaType == MediaType.TV
                val id = withTimeoutOrNull(deadlineMs) { ids.appleId(qid, series) } ?: return home
                appleTitleLink(id, series)
            }
        }
    }

    companion object {
        const val SCREEN_DEADLINE_MS = 5_000L
        const val PRESS_DEADLINE_MS = 8_000L

        /** Početni ekran, ili ekran pretrage kad usluga ima [ServiceInfo.searchUrlPrefix] (Max, #200 item 6). */
        fun homePlan(service: ServiceId, title: String): LaunchPlan.Home {
            val prefix = ServiceCatalog[service].searchUrlPrefix
            val uri = prefix?.let { it + URLEncoder.encode(title, "UTF-8") }
            return LaunchPlan.Home(service, searchHint = title, searchUri = uri)
        }

        /** #200, item 6: P8298 je putanja posle play.max.com/ (formatter P1630 na Wikidata). */
        fun maxTitleLink(maxId: String) = LaunchPlan.TitleLink(
            serviceId = ServiceId.MAX,
            uri = "https://play.max.com/$maxId",
            extras = emptyMap(),
        )

        /**
         * prosirenje-usluga.md §2.2: Wikidata formater bez sluga i zemlje (`/show/<P9751>`, `/movie/<P9586>`);
         * [TV] §6 P3 proverava da li ga aplikacija prima. ID je već proveren regex-om u WikidataClient.
         */
        fun appleTitleLink(appleId: String, series: Boolean) = LaunchPlan.TitleLink(
            serviceId = ServiceId.APPLE_TV,
            uri = "https://tv.apple.com/${if (series) "show" else "movie"}/$appleId",
            extras = emptyMap(),
        )

        /** AD-7: `https://www.netflix.com/title/<id>?source=30` + extra source="30". */
        fun netflixTitleLink(netflixId: String) = LaunchPlan.TitleLink(
            serviceId = ServiceId.NETFLIX,
            uri = "https://www.netflix.com/title/$netflixId?source=30",
            extras = mapOf("source" to "30"),
        )
    }
}
