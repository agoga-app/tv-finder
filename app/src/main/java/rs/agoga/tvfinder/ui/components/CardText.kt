package rs.agoga.tvfinder.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard

/** „2024 · Series“ ili samo „Series“ kad TMDB nema godinu. */
@Composable
fun yearAndType(card: TitleCard): String {
    val type = stringResource(if (card.ref.mediaType == MediaType.TV) R.string.type_series else R.string.type_movie)
    return card.year?.let { stringResource(R.string.poster_year_type, it.toString(), type) } ?: type
}

@Composable
fun cardDescription(card: TitleCard): String {
    val type = stringResource(if (card.ref.mediaType == MediaType.TV) R.string.type_series else R.string.type_movie)
    return stringResource(R.string.poster_card_description, card.title, card.year?.toString() ?: "", type)
}

@Composable
fun serviceName(service: ServiceId): String = stringResource(
    when (service) {
        ServiceId.NETFLIX -> R.string.service_netflix
        ServiceId.MAX -> R.string.service_max
        ServiceId.DISNEY_PLUS -> R.string.service_disney_plus
        ServiceId.PRIME_VIDEO -> R.string.service_prime_video
        ServiceId.APPLE_TV -> R.string.service_apple_tv
    },
)

/** Ključ kartice za FocusGrid i pamćenje fokusa; [prefix] razdvaja isti naslov u predlozima i u mreži. */
fun cardKey(prefix: String, card: TitleCard): String = "$prefix:${card.ref.mediaType}:${card.ref.tmdbId}"
