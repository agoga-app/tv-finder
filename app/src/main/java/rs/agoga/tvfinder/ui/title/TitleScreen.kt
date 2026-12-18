package rs.agoga.tvfinder.ui.title

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TmdbImages
import rs.agoga.tvfinder.ui.components.BackdropImage
import rs.agoga.tvfinder.ui.components.Chip
import rs.agoga.tvfinder.ui.components.NoticeBanner
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.SecondaryButton
import rs.agoga.tvfinder.ui.components.logoPainter
import rs.agoga.tvfinder.ui.components.posterPainter
import rs.agoga.tvfinder.ui.components.serviceName
import rs.agoga.tvfinder.ui.components.yearAndType
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.ui.focus.FocusTarget
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType
import rs.agoga.tvfinder.ui.theme.DesignTokens

object TitleFocus {
    const val RETRY = "retry"
    const val BACK = "back_results"
    /** Priča 2.8: „Find something similar“ kad naslov nema uslugu u regionu. */
    const val SIMILAR = "find_similar"
    fun watch(service: ServiceId) = "watch:$service"
}

/**
 * Početni fokus E2 kad stignu dugmad (0.8-pilot): dugme koje otvara baš naslov (TitleLink), Netflix pa Max pa ostale;
 * bez TitleLink-a prvo dugme po redosledu kataloga. Zapamćen element (povratak sa E3) ima prednost. Bez dugmadi: null.
 */
fun titleInitialFocus(where: WhereToWatch, remembered: String? = null): String? {
    val buttons = (where as? WhereToWatch.Buttons)?.buttons?.takeIf { it.isNotEmpty() } ?: return null
    val keys = buttons.map { TitleFocus.watch(it.service) }
    if (remembered != null && remembered in keys) return remembered
    val linked = buttons.filter { it.plan is LaunchPlan.TitleLink }
        .sortedBy { TITLE_LINK_PRIORITY.indexOf(it.service).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    return TitleFocus.watch((linked.firstOrNull() ?: buttons.first()).service)
}

private val TITLE_LINK_PRIORITY = listOf(ServiceId.NETFLIX, ServiceId.MAX)

/**
 * Redosled fokusa E2: dugmad za gledanje u koloni; bez njih Try again / Back to results.
 * Priča 2.8: naslov bez usluge u regionu ([WhereToWatch.NotInRegion]) ima „Find something similar“ iznad Back-a, ako [similar].
 */
fun titleGrid(where: WhereToWatch, similar: Boolean = false): FocusGrid<String> = FocusGrid(
    when (where) {
        is WhereToWatch.Buttons -> where.buttons.map { listOf(TitleFocus.watch(it.service)) }
        WhereToWatch.Failed -> listOf(listOf(TitleFocus.RETRY), listOf(TitleFocus.BACK))
        is WhereToWatch.NotInRegion -> if (similar) listOf(listOf(TitleFocus.SIMILAR), listOf(TitleFocus.BACK)) else listOf(listOf(TitleFocus.BACK))
        else -> listOf(listOf(TitleFocus.BACK))
    },
)

@Composable
fun TitleScreen(
    viewModel: TitleViewModel,
    rememberedFocus: String?,
    onFocusChanged: (String) -> Unit,
    onBack: () -> Unit,
    /** Zemlja TV-a za poruku „Not available in …“ (#202). */
    country: String = "Serbia",
    onOpenSearchInApp: (service: ServiceId, title: String, originalTitle: String?, yearAndType: String, fromFocus: String) -> Unit,
    /** Priča 2.8: povratak na E1 sa redom „Similar, streaming in <zemlja>“ za ovaj naslov; null = bez dugmeta. */
    onFindSimilar: ((TitleCard) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val card = state.details?.card ?: state.card
    val yearType = yearAndType(card)
    val backdropPath = card.backdropPath ?: state.card.backdropPath

    LaunchedEffect(state.nav) {
        val nav = state.nav as? TitleNav.SearchInApp ?: return@LaunchedEffect
        viewModel.navConsumed()
        onOpenSearchInApp(nav.service, state.details?.serbianTitle ?: card.title, card.originalTitle, yearType, TitleFocus.watch(nav.service))
    }

    // Kad stignu dugmad, fokus ide na ono koje otvara naslov (0.8-pilot), a ne ostaje na nestalom „Back to results“.
    val initial = titleInitialFocus(state.where, rememberedFocus)
    var target by remember { mutableStateOf<FocusTarget<String>?>(null) }
    LaunchedEffect(initial) {
        if (initial != null) target = FocusTarget(initial, (target?.seq ?: 0L) + 1)
    }

    // Hero v2 (DESIGN.md, odluka 3): slika naslova preko celog ekrana (w1280) ispod gradijenta sleva i odozdo;
    // bez slike ista kompozicija na {colors.bg}, plakat 200 dp desno.
    Box(modifier = Modifier.fillMaxSize()) {
        if (backdropPath != null) {
            BackdropImage(url = TmdbImages.backdrop(backdropPath, DesignTokens.Hero.BACKDROP_SIZE), modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(0f to AppColors.bg, 0.3f to AppColors.bg.copy(alpha = 0.75f), 0.62f to AppColors.bgClear),
                ),
            )
            Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to AppColors.bgClear, 1f to AppColors.bg)))
        } else {
            PosterArt(
                posterPath = card.posterPath,
                title = card.title,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = AppDimens.safeX + AppDimens.s8),
            )
        }
        FocusHost(
            grid = titleGrid(state.where, similar = onFindSimilar != null),
            remembered = rememberedFocus,
            focusTarget = target,
            modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
        ) { requesterFor, focused ->
            val focus: (String) -> Unit = { key ->
                focused(key)
                onFocusChanged(key)
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(AppDimens.s3, Alignment.CenterVertically),
                modifier = Modifier.width(AppDimens.heroColumnWidth).fillMaxHeight().verticalScroll(rememberScrollState()),
            ) {
                Text(text = card.title, style = AppType.hero, color = AppColors.inkPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s3)) {
                    card.year?.let { Chip(text = it.toString()) }
                    Chip(text = stringResource(if (card.ref.mediaType == MediaType.TV) R.string.type_series else R.string.type_movie))
                }
                card.overview.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = AppType.body,
                        color = AppColors.inkSecondary,
                        maxLines = DesignTokens.Hero.OVERVIEW_LINES,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(AppDimens.heroOverviewWidth).padding(bottom = AppDimens.s3),
                    )
                }
                state.missingService?.let { NoticeBanner(text = stringResource(R.string.title_service_missing, serviceName(it))) }
                when (val where = state.where) {
                    WhereToWatch.Loading -> {
                        Text(text = stringResource(R.string.title_loading), style = AppType.body, color = AppColors.inkMuted)
                        BackToResults(requesterFor, focus, onBack)
                    }
                    WhereToWatch.Failed -> {
                        NoticeBanner(text = stringResource(R.string.title_cant_load))
                        PrimaryButton(
                            text = stringResource(R.string.try_again),
                            contentDescription = stringResource(R.string.try_again),
                            focusRequester = requesterFor(TitleFocus.RETRY),
                            onFocused = { focus(TitleFocus.RETRY) },
                            onClick = viewModel::load,
                            modifier = Modifier.width(AppDimens.heroButtonWidth),
                        )
                        BackToResults(requesterFor, focus, onBack)
                    }
                    is WhereToWatch.NotInRegion -> {
                        Text(text = stringResource(R.string.title_not_in_serbia, country), style = AppType.title, color = AppColors.inkPrimary)
                        RentBuy(where.rent, where.buy)
                        onFindSimilar?.let { find ->
                            PrimaryButton(
                                text = stringResource(R.string.title_find_similar),
                                contentDescription = stringResource(R.string.title_find_similar),
                                focusRequester = requesterFor(TitleFocus.SIMILAR),
                                onFocused = { focus(TitleFocus.SIMILAR) },
                                onClick = { find(state.card) },
                                modifier = Modifier.width(AppDimens.heroButtonWidth),
                            )
                        }
                        BackToResults(requesterFor, focus, onBack)
                    }
                    is WhereToWatch.NoneInstalled -> {
                        Text(text = stringResource(R.string.title_none_installed), style = AppType.title, color = AppColors.inkPrimary)
                        if (where.availableOn.isNotEmpty()) {
                            ServiceLine(stringResource(R.string.title_available_on, where.availableOn.joinToString()))
                        }
                        RentBuy(where.rent, where.buy)
                        BackToResults(requesterFor, focus, onBack)
                    }
                    is WhereToWatch.Buttons -> {
                        where.buttons.forEach { button ->
                            val name = serviceName(button.service)
                            val key = TitleFocus.watch(button.service)
                            val label = if (button.plan is LaunchPlan.TitleLink) {
                                stringResource(R.string.title_watch_on, name)
                            } else {
                                stringResource(R.string.title_open, name)
                            }
                            PrimaryButton(
                                text = label,
                                contentDescription = label,
                                focusRequester = requesterFor(key),
                                onFocused = { focus(key) },
                                onClick = { viewModel.watch(button) },
                                play = true,
                                logo = logoPainter(serviceLogoPath(state.details, button.service)),
                                modifier = Modifier.width(AppDimens.heroButtonWidth),
                            )
                            if (button.plan is LaunchPlan.Home) {
                                Text(
                                    text = stringResource(R.string.title_search_in_hint, name),
                                    style = AppType.label,
                                    color = AppColors.inkSecondary,
                                    modifier = Modifier.padding(start = AppDimens.s5),
                                )
                            }
                        }
                        if (where.alsoOn.isNotEmpty()) {
                            val names = where.alsoOn.map {
                                if (it.notInstalled) stringResource(R.string.title_not_installed, it.name) else it.name
                            }
                            ServiceLine(stringResource(R.string.title_also_on, names.joinToString()))
                        }
                        RentBuy(where.rent, where.buy)
                    }
                }
                Text(text = stringResource(R.string.tmdb_attribution), style = AppType.caption, color = AppColors.inkMuted)
            }
        }
    }
}

/** Logo usluge za dugme Watch (v2): TMDB logo pružaoca iz iste dostupnosti koju već imamo (bez novog poziva). */
internal fun serviceLogoPath(details: TitleDetails?, service: ServiceId): String? {
    val av = details?.availability ?: return null
    return (av.streaming + av.rent + av.buy).firstOrNull { ServiceCatalog.byProviderId(it.providerId)?.id == service }?.logoPath
}

@Composable
private fun PosterArt(posterPath: String?, title: String, modifier: Modifier = Modifier) {
    val painter = posterPainter(posterPath)
    val shape = RoundedCornerShape(AppDimens.roundedMd)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(AppDimens.heroFallbackPoster)
            .aspectRatio(DesignTokens.PosterCard.ASPECT)
            .clip(shape)
            .background(AppColors.surfaceRaised, shape),
    ) {
        if (painter != null) {
            Image(painter = painter, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(text = title, style = AppType.headline, color = AppColors.inkPrimary, textAlign = TextAlign.Center, modifier = Modifier.padding(AppDimens.s3))
        }
    }
}

@Composable
private fun BackToResults(requesterFor: (String) -> FocusRequester, focus: (String) -> Unit, onBack: () -> Unit) {
    SecondaryButton(
        text = stringResource(R.string.back_to_results),
        contentDescription = stringResource(R.string.back_to_results),
        focusRequester = requesterFor(TitleFocus.BACK),
        onFocused = { focus(TitleFocus.BACK) },
        onClick = onBack,
    )
}

@Composable
private fun ServiceLine(text: String) {
    Text(text = text, style = AppType.body, color = AppColors.inkSecondary)
}

@Composable
private fun RentBuy(rent: List<String>, buy: List<String>) {
    if (rent.isNotEmpty()) ServiceLine(stringResource(R.string.title_rent, rent.joinToString()))
    if (buy.isNotEmpty()) ServiceLine(stringResource(R.string.title_buy, buy.joinToString()))
}
