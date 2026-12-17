package rs.agoga.tvfinder.domain.usecase

import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import java.text.Normalizer

/** Jedan logo na kartici rezultata; [installed] = usluga iz kataloga koja je na TV-u (ide prva, istaknuta). */
data class CardLogo(val name: String, val logoPath: String?, val installed: Boolean)

/** Red ispod naslova na kartici rezultata (prototip #200). */
sealed interface CardWhereLine {
    /** Pretplata ili besplatno (free/ads) u regionu TV-a: imena, npr. "Netflix" ili "Max · Disney+". */
    data class Streaming(val names: List<String>) : CardWhereLine
    data object RentBuy : CardWhereLine
    data object NotStreaming : CardWhereLine
}

data class CardWhere(val logos: List<CardLogo>, val line: CardWhereLine)

/** Gde se naslov gleda, sažeto za karticu (prototip #200). Mapiranje provider_id -> usluga ide kroz ServiceCatalog. */
object CardWhereFormatter {
    const val MAX_LOGOS = 3
    const val MAX_NAMES = 3
    const val SEPARATOR = " · "

    fun summarize(av: Availability, installed: Set<ServiceId>): CardWhere {
        if (av.streaming.isNotEmpty()) {
            val ordered = order(av.streaming, installed)
            return CardWhere(ordered.take(MAX_LOGOS), CardWhereLine.Streaming(ordered.map { it.name }))
        }
        val paid = (av.rent + av.buy).distinctBy { it.providerId }
        if (paid.isNotEmpty()) return CardWhere(order(paid, installed).take(MAX_LOGOS), CardWhereLine.RentBuy)
        return CardWhere(emptyList(), CardWhereLine.NotStreaming)
    }

    /** "Netflix", "Max · Disney+", najviše [MAX_NAMES] imena pa "+N". */
    fun streamingText(names: List<String>): String {
        val shown = names.take(MAX_NAMES).joinToString(SEPARATOR)
        val rest = names.size - MAX_NAMES
        return if (rest > 0) "$shown +$rest" else shown
    }

    /** Usluge iz kataloga se spajaju po usluzi (Netflix i Netflix sa reklamama su jedno); instalirane prve. */
    private fun order(providers: List<Provider>, installed: Set<ServiceId>): List<CardLogo> {
        val catalog = mutableListOf<Pair<ServiceId, CardLogo>>()
        val others = mutableListOf<CardLogo>()
        for (p in providers) {
            val info = ServiceCatalog.byProviderId(p.providerId)
            if (info == null) {
                if (others.none { it.name == p.name }) others += CardLogo(p.name, p.logoPath, installed = false)
            } else if (catalog.none { it.first == info.id }) {
                catalog += info.id to CardLogo(info.displayName, p.logoPath, installed = info.id in installed)
            }
        }
        val catalogOrder = ServiceCatalog.all.map { it.id }
        val sortedCatalog = catalog.sortedWith(compareBy({ !it.second.installed }, { catalogOrder.indexOf(it.first) })).map { it.second }
        return sortedCatalog.filter { it.installed } + sortedCatalog.filterNot { it.installed } + others
    }
}

/**
 * Rangiranje rezultata TMDB `search/multi` (prototip #200): `search/multi` vraća i šum ("Voyage of a Hand" za "dune").
 * Prvo tačan naziv, pa naziv koji počinje upitom (cela reč), pa naziv koji sadrži upit; unutar grupe popularnost,
 * pa broj glasova. Izbacuje se sve bez plakata i sa manje od [MIN_VOTES_WITHOUT_POSTER] glasova.
 */
object TitleRanking {
    const val MIN_VOTES_WITHOUT_POSTER = 5

    fun isNoise(card: TitleCard): Boolean = card.posterPath == null && card.voteCount < MIN_VOTES_WITHOUT_POSTER

    fun rank(query: String, cards: List<TitleCard>): List<TitleCard> {
        val q = normalize(query)
        return cards.filterNot(::isNoise)
            .sortedWith(
                compareByDescending<TitleCard> { relevance(q, it) }
                    .thenByDescending { it.popularity }
                    .thenByDescending { it.voteCount },
            )
    }

    /** 3 = tačno, 2 = počinje upitom kao celom rečju, 1 = sadrži upit, 0 = ništa; bolji od naziva i originalnog naziva. */
    fun relevance(normalizedQuery: String, card: TitleCard): Int {
        if (normalizedQuery.isEmpty()) return 0
        return listOf(card.title, card.originalTitle).maxOf { name ->
            val t = normalize(name)
            when {
                t == normalizedQuery -> 3
                t.startsWith("$normalizedQuery ") -> 2
                t.contains(normalizedQuery) -> 1
                else -> 0
            }
        }
    }

    /** Mala slova, bez dijakritika i interpunkcije, jedan razmak. */
    fun normalize(text: String): String {
        val noMarks = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return noMarks.replace('đ', 'd').replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    }
}
