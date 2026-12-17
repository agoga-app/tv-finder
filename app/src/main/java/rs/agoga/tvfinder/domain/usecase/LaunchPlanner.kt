package rs.agoga.tvfinder.domain.usecase

import kotlinx.coroutines.withTimeoutOrNull
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleLinkStrategy
import rs.agoga.tvfinder.domain.port.NetflixIdPort

/** Jedino mesto koje mapira TMDB provider_id u ServiceId (AD-5, AD-6). */
object AvailabilityResolver {
    data class Resolved(
        /** Usluge iz kataloga u pretplati u RS, redom Netflix -> Max -> Disney+. */
        val subscription: List<ServiceId>,
        /** Ostali pružaoci u pretplati koji nisu u katalogu (bez dugmeta, FR-10). */
        val otherSubscription: List<Provider>,
        val rent: List<Provider>,
        val buy: List<Provider>,
        val notAvailableInSerbia: Boolean,
    )

    fun resolve(av: Availability): Resolved {
        val inCatalog = av.flatrate.mapNotNull { ServiceCatalog.byProviderId(it.providerId)?.id }.toSet()
        return Resolved(
            subscription = ServiceCatalog.all.map { it.id }.filter { it in inCatalog },
            otherSubscription = av.flatrate.filter { ServiceCatalog.byProviderId(it.providerId) == null },
            rent = av.rent,
            buy = av.buy,
            notAvailableInSerbia = av.isEmpty,
        )
    }
}

/** Plan pokretanja pre prikaza dugmeta (AD-7). */
class LaunchPlanner(
    private val netflixIds: NetflixIdPort,
    private val wikidataDeadlineMs: Long = 2_000,
) {
    /** Planovi za usluge koje su u pretplati u RS i instalirane, redom iz kataloga. */
    suspend fun plans(details: TitleDetails, installed: Set<ServiceId>): List<LaunchPlan> =
        AvailabilityResolver.resolve(details.availabilityRs).subscription
            .filter { it in installed }
            .map { plan(it, details) }

    suspend fun plan(service: ServiceId, details: TitleDetails): LaunchPlan {
        val info = ServiceCatalog[service]
        val home = LaunchPlan.Home(service, searchHint = details.card.title)
        if (!info.titleLinkVerified) return home
        return when (info.titleLinkStrategy) {
            TitleLinkStrategy.HOME_ONLY -> home
            TitleLinkStrategy.NETFLIX_WIKIDATA_P1874 -> {
                val qid = details.wikidataId ?: return home
                val id = withTimeoutOrNull(wikidataDeadlineMs) { netflixIds.netflixId(qid) } ?: return home
                netflixTitleLink(id)
            }
        }
    }

    companion object {
        /** AD-7: `https://www.netflix.com/title/<id>?source=30` + extra source="30". */
        fun netflixTitleLink(netflixId: String) = LaunchPlan.TitleLink(
            serviceId = ServiceId.NETFLIX,
            uri = "https://www.netflix.com/title/$netflixId?source=30",
            extras = mapOf("source" to "30"),
        )
    }
}
