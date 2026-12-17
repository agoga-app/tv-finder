package rs.agoga.tvfinder.domain.usecase

import kotlinx.coroutines.withTimeoutOrNull
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleLinkStrategy
import rs.agoga.tvfinder.domain.port.MaxIdPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import java.net.URLEncoder

/** Jedino mesto koje mapira TMDB provider_id u ServiceId (AD-5, AD-6). */
object AvailabilityResolver {
    data class Resolved(
        /** Usluge iz kataloga u pretplati (ili free/ads) u regionu TV-a, redom Netflix -> Max -> Disney+. */
        val subscription: List<ServiceId>,
        /** Ostali pružaoci u pretplati koji nisu u katalogu (bez dugmeta, FR-10). */
        val otherSubscription: List<Provider>,
        val rent: List<Provider>,
        val buy: List<Provider>,
        val notAvailableInSerbia: Boolean,
    )

    fun resolve(av: Availability): Resolved {
        val inCatalog = av.streaming.mapNotNull { ServiceCatalog.byProviderId(it.providerId)?.id }.toSet()
        return Resolved(
            subscription = ServiceCatalog.all.map { it.id }.filter { it in inCatalog },
            otherSubscription = av.streaming.filter { ServiceCatalog.byProviderId(it.providerId) == null },
            rent = av.rent,
            buy = av.buy,
            notAvailableInSerbia = av.isEmpty,
        )
    }
}

/** Plan pokretanja pre prikaza dugmeta (AD-7). */
class LaunchPlanner(
    private val netflixIds: NetflixIdPort,
    /** #202 item 8: 2 s je bilo malo za prvu TLS vezu ka Wikidata na TV-u; plan je ispadao Home. */
    private val wikidataDeadlineMs: Long = SCREEN_DEADLINE_MS,
    private val maxIds: MaxIdPort? = null,
) {
    /** Planovi za usluge koje su u pretplati u RS i instalirane, redom iz kataloga. */
    suspend fun plans(details: TitleDetails, installed: Set<ServiceId>): List<LaunchPlan> =
        AvailabilityResolver.resolve(details.availabilityRs).subscription
            .filter { it in installed }
            .map { plan(it, details) }

    /** Usluga ume da otvori baš naslov, a naslov ima Wikidata ID: vredi ponovo pitati Wikidata pre E3. */
    fun canLinkTitle(service: ServiceId, details: TitleDetails): Boolean {
        val info = ServiceCatalog[service]
        return info.titleLinkVerified && info.titleLinkStrategy != TitleLinkStrategy.HOME_ONLY && details.wikidataId != null &&
            (info.titleLinkStrategy != TitleLinkStrategy.MAX_WIKIDATA_P8298 || maxIds != null)
    }

    suspend fun plan(service: ServiceId, details: TitleDetails, deadlineMs: Long = wikidataDeadlineMs): LaunchPlan {
        val p = planUntraced(service, details, deadlineMs)
        PlanTrace.log(
            "plan $service ${details.card.ref.mediaType} ${details.card.ref.tmdbId} wikidata_id=${details.wikidataId} " +
                "rok=$deadlineMs ms: ${if (p is LaunchPlan.TitleLink) "TitleLink" else "Home"}",
        )
        return p
    }

    private suspend fun planUntraced(service: ServiceId, details: TitleDetails, deadlineMs: Long): LaunchPlan {
        val info = ServiceCatalog[service]
        val home = homePlan(service, details.card.title)
        if (!info.titleLinkVerified) return home
        return when (info.titleLinkStrategy) {
            TitleLinkStrategy.HOME_ONLY -> home
            TitleLinkStrategy.NETFLIX_WIKIDATA_P1874 -> {
                val qid = details.wikidataId ?: return home
                var finished = false
                val id = withTimeoutOrNull(deadlineMs) { netflixIds.netflixId(qid).also { finished = true } }
                if (id == null) PlanTrace.log("plan NETFLIX $qid: ${if (finished) "Netflix ID nema" else "rok $deadlineMs ms istekao"}")
                id ?: return home
                netflixTitleLink(id)
            }
            TitleLinkStrategy.MAX_WIKIDATA_P8298 -> {
                val qid = details.wikidataId ?: return home
                val ids = maxIds ?: return home
                val id = withTimeoutOrNull(deadlineMs) { ids.maxId(qid) } ?: return home
                maxTitleLink(id)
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

        /** PROTOTIP (#200, item 6): P8298 je putanja posle play.max.com/ (formatter P1630 na Wikidata). */
        fun maxTitleLink(maxId: String) = LaunchPlan.TitleLink(
            serviceId = ServiceId.MAX,
            uri = "https://play.max.com/$maxId",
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
