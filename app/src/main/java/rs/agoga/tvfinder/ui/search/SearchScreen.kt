package rs.agoga.tvfinder.ui.search

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TmdbImages
import rs.agoga.tvfinder.domain.usecase.CardWhere
import rs.agoga.tvfinder.domain.usecase.CardWhereFormatter
import rs.agoga.tvfinder.domain.usecase.CardWhereLine
import rs.agoga.tvfinder.ui.components.BackdropImage
import rs.agoga.tvfinder.ui.components.Chip
import rs.agoga.tvfinder.ui.components.IconKind
import rs.agoga.tvfinder.ui.components.NoticeBanner
import rs.agoga.tvfinder.ui.components.PosterCard
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.SecondaryButton
import rs.agoga.tvfinder.ui.components.ServiceBadges
import rs.agoga.tvfinder.ui.components.TextInput
import rs.agoga.tvfinder.ui.components.cardDescription
import rs.agoga.tvfinder.ui.components.cardKey
import rs.agoga.tvfinder.ui.components.posterPainter
import rs.agoga.tvfinder.ui.focus.Direction
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.ui.focus.FocusTarget
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppMotion
import rs.agoga.tvfinder.ui.theme.AppType
import rs.agoga.tvfinder.ui.theme.DesignTokens

/** Ključevi fokusa na E1 koji nisu kartice. */
object SearchFocus {
    const val OPEN_KEYS = "open_keys"
    const val QUERY = "query"
    const val PHONE = "phone"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val RETRY = "retry"
    const val ERROR_KEYS = "error_keys"
    const val SHOW_ALL = "show_all"
    const val SUGGESTION = "s"
    const val TITLE = "t"
}

/**
 * Redovi fokusa E1 iz stanja (čist Kotlin, pod JVM testom). v2 (DESIGN.md #240): predlozi i naslovi su svaki
 * jedan vodoravni red koji klizi; gore/dole ide između redova.
 */
fun searchRows(state: SearchUiState): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    if (state.keysMissing) rows += listOf(SearchFocus.OPEN_KEYS)
    rows += listOf(SearchFocus.QUERY, SearchFocus.PHONE, SearchFocus.SEARCH, SearchFocus.SETTINGS)
    when (val phase = state.phase) {
        is SearchPhase.Results -> {
            if (phase.suggestions.isNotEmpty()) rows += phase.suggestions.map { cardKey(SearchFocus.SUGGESTION, it.card) }
            if (phase.titles.isNotEmpty()) rows += phase.titles.map { cardKey(SearchFocus.TITLE, it) }
            if (phase.hiddenCount > 0 && !state.showAll) rows += listOf(SearchFocus.SHOW_ALL)
        }
        is SearchPhase.NothingStreaming -> rows += listOf(SearchFocus.SHOW_ALL)
        is SearchPhase.Failed -> rows += listOf(
            if (phase.failure == SearchFailure.TMDB_KEY_MISSING || phase.failure == SearchFailure.TMDB_KEY_REJECTED) {
                SearchFocus.ERROR_KEYS
            } else {
                SearchFocus.RETRY
            },
        )
        else -> Unit
    }
    return rows
}

/** Redosled fokusa E1 iz stanja (čist Kotlin, pod JVM testom). */
fun searchGrid(state: SearchUiState): FocusGrid<String> = FocusGrid(searchRows(state))

/** Zaglavlje (keys + traka upita) je fiksno; sve ispod je oblast rezultata (#200). */
fun isHeaderKey(key: String?): Boolean =
    key == SearchFocus.OPEN_KEYS || key == SearchFocus.QUERY || key == SearchFocus.PHONE || key == SearchFocus.SEARCH ||
        key == SearchFocus.SETTINGS

/** Gore iz prvog reda ispod trake upita uvek vraća na polje upita (#200), bez obzira na kolonu. */
fun searchRedirect(state: SearchUiState, from: String, direction: Direction): String? {
    if (direction != Direction.UP) return null
    val rows = searchRows(state)
    val queryRow = rows.indexOfFirst { SearchFocus.QUERY in it }
    return if (rows.getOrNull(queryRow + 1)?.contains(from) == true) SearchFocus.QUERY else null
}

/**
 * N7 (pregled 5.1): redovi kartica su LazyRow, pa kartica van ekrana nije komponovana i fokus ne može na nju.
 * Gore/dole u red kartica zato ide na najbližu karticu koja se u tom redu VIDI ([visible] su indeksi potpuno vidljivih,
 * null ako red još nije izmeren). Čist Kotlin, pod JVM testom.
 */
fun clampToVisible(rail: List<String>, wanted: String, visible: IntRange?): String {
    val i = rail.indexOf(wanted)
    if (i < 0 || visible == null || visible.isEmpty()) return wanted
    return rail[i.coerceIn(visible.first, visible.last.coerceAtMost(rail.lastIndex))]
}

/** Početni indeks reda: zapamćena kartica (povratak sa E2) mora biti komponovana da bi dobila fokus. */
fun initialRailIndex(rail: List<String>, remembered: String?): Int = rail.indexOf(remembered).coerceAtLeast(0)

/**
 * Back na E1 (#200): ako ima rezultata (ili poruke) i fokus nije u polju upita, prvi Back vraća fokus u polje.
 * Tokom čekanja (Loading, i traženje „Similar“, priča 2.8) Back uvek ostaje u aplikaciji i prekida upit, bez obzira gde je fokus (#194).
 */
fun searchConsumesBack(state: SearchUiState, focusedKey: String?): Boolean =
    SearchViewModel.isWaiting(state.phase) || (focusedKey != SearchFocus.QUERY && state.phase !is SearchPhase.Idle)

/** Ime zemlje za poruke, npr. "Serbia" (#202). */
fun countryName(region: DetectedRegion): String =
    runCatching { Locale.Builder().setRegion(region.code).build().getDisplayCountry(Locale.ENGLISH) }.getOrNull()
        ?.ifBlank { null } ?: region.code

/** Prvi rezultat (predlog, pa naslov): tu ide fokus kad stignu rezultati upita. */
fun firstResultKey(state: SearchUiState): String? = (state.phase as? SearchPhase.Results)?.let { r ->
    r.suggestions.firstOrNull()?.let { cardKey(SearchFocus.SUGGESTION, it.card) } ?: r.titles.firstOrNull()?.let { cardKey(SearchFocus.TITLE, it) }
}

/** Naslov u panelu iznad reda (v2): kartica i, za predlog, razlog. */
data class PanelEntry(val card: TitleCard, val reason: String?)

/** Kartica za ključ fokusa ([key] iz [cardKey]); null za zaglavlje i dugmad. Čist Kotlin, pod JVM testom. */
fun panelEntry(phase: SearchPhase.Results, key: String?): PanelEntry? {
    key ?: return null
    phase.suggestions.firstOrNull { cardKey(SearchFocus.SUGGESTION, it.card) == key }?.let { return PanelEntry(it.card, it.reason) }
    return phase.titles.firstOrNull { cardKey(SearchFocus.TITLE, it) == key }?.let { PanelEntry(it, null) }
}

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    rememberedFocus: String?,
    onFocusChanged: (String) -> Unit,
    onOpenTitle: (TitleCard, String) -> Unit,
    onOpenSettings: (String) -> Unit,
    onOpenKeys: (String) -> Unit,
    /** Back ide samo kroz AppRoot (jedini rukovalac Back-a): E1 prijavljuje radnju kad želi da potroši Back, null kad ne. */
    onRootBack: ((() -> Unit)?) -> Unit = {},
) {
    val stateHolder = viewModel.state.collectAsState()
    val state by stateHolder
    val grid = searchGrid(state)
    // Fokus je podignut u stanja koja čitaju samo panel, pozadina i Back (v2, performanse): pomeranje fokusa
    // ne rekomponuje redove kartica, samo dve kartice koje menjaju izgled (u fazi crtanja).
    val focusedKey = remember { mutableStateOf(rememberedFocus) }
    val panelKey = remember { mutableStateOf(rememberedFocus?.takeUnless(::isHeaderKey)) }
    val country = countryName(viewModel.region)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    // Zahtevi za pomeranje fokusa: prvi rezultat posle upita (EXPERIENCE.md E1) i polje upita posle Back-a (#200).
    var targetSeq by remember { mutableLongStateOf(0L) }
    var target by remember { mutableStateOf<FocusTarget<String>?>(null) }
    val firstKey = if (state.focusFirstResult) firstResultKey(state) else null
    LaunchedEffect(firstKey, state.resultsSeq) {
        if (firstKey != null) {
            panelKey.value = firstKey
            target = FocusTarget(firstKey, ++targetSeq)
            viewModel.firstResultFocused()
        }
    }

    // Otvoren QR ekran troši Back i zatvara se (0.8-pilot).
    val consumesBack by remember {
        derivedStateOf { stateHolder.value.phone != null || searchConsumesBack(stateHolder.value, focusedKey.value) }
    }
    val backToQuery by rememberUpdatedState {
        when {
            state.phone != null -> viewModel.dismissPhoneInput()
            else -> {
                // #194: Back tokom čekanja prekida upit; tekst ostaje u polju, fokus ide u polje.
                if (SearchViewModel.isWaiting(state.phase)) viewModel.cancel()
                target = FocusTarget(SearchFocus.QUERY, ++targetSeq)
            }
        }
    }
    DisposableEffect(consumesBack) {
        onRootBack(if (consumesBack) ({ backToQuery() }) else null)
        onDispose { onRootBack(null) }
    }

    // N5 (pregled 5.1): kad se QR ekran zatvori (Close, Back, istek), fokus se vraća na „Type on phone“, ne na
    // zapamćen fokus iz trenutka kad je ekran nastao. Posle upita sa telefona fokus ide na prvi rezultat (focusFirstResult).
    val phoneOpen = state.phone != null
    var phoneWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(phoneOpen) {
        // Upit sa telefona je već pokrenuo pretragu (Loading): fokus tada čeka prvi rezultat, ne ide na dugme.
        val searching = state.phase is SearchPhase.Loading || state.focusFirstResult
        if (phoneWasOpen && !phoneOpen && !searching) target = FocusTarget(SearchFocus.PHONE, ++targetSeq)
        phoneWasOpen = phoneOpen
    }

    state.phone?.let { phone ->
        PhoneInputOverlay(phone = phone, onClose = viewModel::dismissPhoneInput)
        return
    }

    val results = state.phase as? SearchPhase.Results
    val rails = rememberRails(results, state.resultsSeq, rememberedFocus)
    Box(modifier = Modifier.fillMaxSize()) {
        if (results != null) SearchBackdrop(results, panelKey)
        FocusHost(
            grid = grid,
            remembered = rememberedFocus,
            focusTarget = target,
            redirect = { from, direction ->
                searchRedirect(state, from, direction) ?: rails.redirect(grid, from, direction)
            },
            modifier = Modifier.fillMaxSize().padding(top = AppDimens.safeY),
        ) { requesterFor, focused ->
            val focus: (String) -> Unit = { key ->
                focused(key)
                focusedKey.value = key
                if (!isHeaderKey(key) && key != SearchFocus.SHOW_ALL) panelKey.value = key
                onFocusChanged(key)
                // Povratak u zaglavlje vraća i redove na vrh.
                if (isHeaderKey(key)) scope.launch { scroll.animateScrollTo(0) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s4), modifier = Modifier.fillMaxSize()) {
                // Zaglavlje je fiksno (#200): nikad ne skroluje.
                if (state.keysMissing) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AppDimens.s4),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = AppDimens.safeX),
                    ) {
                        NoticeBanner(text = stringResource(R.string.keys_prompt))
                        PrimaryButton(
                            text = stringResource(R.string.open_keys),
                            contentDescription = stringResource(R.string.open_keys),
                            focusRequester = requesterFor(SearchFocus.OPEN_KEYS),
                            onFocused = { focus(SearchFocus.OPEN_KEYS) },
                            onClick = { onOpenKeys(SearchFocus.OPEN_KEYS) },
                        )
                    }
                }
                QueryBar(state, viewModel, requesterFor, focus, onOpenSettings) { target = null }
                if (results != null) {
                    TitlePanel(results, panelKey, state.installed, country)
                    Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                        Rails(results, state, viewModel, country, rails, requesterFor, focus, onOpenTitle)
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(AppDimens.s5),
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = AppDimens.safeX).verticalScroll(scroll),
                    ) {
                        Messages(state, viewModel, country, requesterFor, focus, onOpenKeys)
                    }
                }
            }
        }
    }
}

/**
 * Slika fokusiranog naslova gore desno (DESIGN.md Imagery v2): 62 % visine, w780, gradijent sleva do 40 % širine,
 * gradijent odozdo i tamni pojas 115 dp iza zaglavlja. Čita samo [panelKey], pa se samo ona rekomponuje.
 */
@Composable
private fun SearchBackdrop(results: SearchPhase.Results, panelKey: State<String?>) {
    val url by remember(results) {
        derivedStateOf {
            val entry = panelEntry(results, panelKey.value) ?: panelEntry(results, firstResultKey(results))
            TmdbImages.backdrop(entry?.card?.backdropPath, DesignTokens.SearchBackdrop.IMAGE_SIZE)
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight(DesignTokens.SearchBackdrop.HEIGHT_FRACTION)
                .aspectRatio(BACKDROP_ASPECT),
        ) {
            BackdropImage(url = url, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0f to AppColors.bg,
                        DesignTokens.SearchBackdrop.LEFT_FADE_END to AppColors.bgClear,
                    ),
                ),
            )
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.55f to AppColors.bgClear, 1f to AppColors.bg),
                ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppDimens.searchTopBand)
                .background(Brush.verticalGradient(listOf(AppColors.bgTopBand, AppColors.bgClear))),
        )
    }
}

private const val BACKDROP_ASPECT = 16f / 9f

private fun firstResultKey(results: SearchPhase.Results): String? =
    results.suggestions.firstOrNull()?.let { cardKey(SearchFocus.SUGGESTION, it.card) } ?: results.titles.firstOrNull()?.let { cardKey(SearchFocus.TITLE, it) }

/**
 * Panel fokusiranog naslova (v2, odluka 2): naziv `display`, čipovi godina/tip, značke usluga i „On Netflix and Max“,
 * opis 2 reda (za predlog: razlog). Prati fokus tek kad stoji 150 ms, pa fade 200 ms; u zaglavlju zadržava poslednji.
 */
@Composable
private fun TitlePanel(results: SearchPhase.Results, panelKey: State<String?>, installed: Set<ServiceId>, country: String) {
    val target by remember(results) {
        derivedStateOf { panelEntry(results, panelKey.value) ?: panelEntry(results, firstResultKey(results)) }
    }
    var shown by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (shown == null || shown?.card?.ref == target?.card?.ref) {
            shown = target
        } else {
            delay(AppMotion.SETTLE_MS)
            shown = target
        }
    }
    Crossfade(targetState = shown, animationSpec = AppMotion.panel(), label = "panel", modifier = Modifier.padding(horizontal = AppDimens.safeX)) { entry ->
        if (entry != null) PanelContent(entry, results.availability[entry.card.ref]?.let { CardWhereFormatter.summarize(it, installed) }, country)
    }
}

@Composable
private fun PanelContent(entry: PanelEntry, where: CardWhere?, country: String) {
    val card = entry.card
    Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s2), modifier = Modifier.fillMaxWidth()) {
        Text(text = card.title, style = AppType.display, color = AppColors.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s3), verticalAlignment = Alignment.CenterVertically) {
            card.year?.let { Chip(text = it.toString()) }
            Chip(text = stringResource(if (card.ref.mediaType == MediaType.TV) R.string.type_series else R.string.type_movie))
            if (where != null) {
                if (where.logos.isNotEmpty()) ServiceBadges(logos = where.logos, size = AppDimens.panelBadge)
                val line = when (val l = where.line) {
                    is CardWhereLine.Streaming -> stringResource(R.string.panel_on, CardWhereFormatter.streamingText(l.names))
                    CardWhereLine.RentBuy -> stringResource(R.string.where_rent_buy)
                    CardWhereLine.NotStreaming -> stringResource(R.string.where_not_streaming, country)
                }
                Text(text = line, style = AppType.body, color = AppColors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val text = entry.reason?.let { stringResource(R.string.search_reason, it) } ?: card.overview
        Text(
            text = text,
            style = AppType.body,
            color = if (entry.reason != null) AppColors.inkPrimary else AppColors.inkSecondary,
            minLines = DesignTokens.TitlePanel.OVERVIEW_LINES,
            maxLines = DesignTokens.TitlePanel.OVERVIEW_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Redovi kartica (v2): „Recommended by Claude“ i „Titles · N results“, svaki jedan vodoravni red od ivice do ivice
 * ekrana; prva kartica na safe-x, fokusirana uvek unutar sigurne zone ([SafeZoneSpec]). Blok reda (naslov + red)
 * se ceo dovodi u vidljivi deo kad dobije fokus, da sjaj i uvećanje ne budu odsečeni.
 */
@Composable
private fun ColumnScope.Rails(
    results: SearchPhase.Results,
    state: SearchUiState,
    viewModel: SearchViewModel,
    country: String,
    rails: RailStates,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    onOpenTitle: (TitleCard, String) -> Unit,
) {
    results.notice?.let { NoticeBanner(text = noticeText(it), modifier = Modifier.padding(horizontal = AppDimens.safeX, vertical = AppDimens.s2)) }
    // Priča 2.8: poruka ostaje iznad reda „Similar, streaming in <zemlja>“.
    if (results.similar) {
        Text(
            text = stringResource(R.string.where_nothing_streaming, results.text, country),
            style = AppType.body,
            color = AppColors.inkSecondary,
            modifier = Modifier.padding(horizontal = AppDimens.safeX, vertical = AppDimens.s2),
        )
    }
    val suggestionsHeader = if (results.similar) {
        stringResource(R.string.similar_header, country)
    } else {
        stringResource(R.string.search_suggestions_header)
    }
    if (results.suggestions.isNotEmpty()) {
        RailBlock(suggestionsHeader, null, rails.suggestionKeys, rails.suggestions) { i ->
            val s = results.suggestions[i]
            val key = rails.suggestionKeys[i]
            ResultCard(s.card, stringResource(R.string.search_suggestion_description, cardDescription(s.card), s.reason), key, results, state.installed, country, requesterFor, focus, onOpenTitle)
        }
    } else if (results.claudePending) {
        Text(
            text = stringResource(R.string.search_finding_suggestions),
            style = AppType.label,
            color = AppColors.inkMuted,
            modifier = Modifier.padding(horizontal = AppDimens.safeX, vertical = AppDimens.s2),
        )
    }
    if (results.titles.isNotEmpty()) {
        RailBlock(stringResource(R.string.search_titles_header), stringResource(R.string.search_titles_count, results.titles.size), rails.titleKeys, rails.titles) { i ->
            val c = results.titles[i]
            ResultCard(c, cardDescription(c), rails.titleKeys[i], results, state.installed, country, requesterFor, focus, onOpenTitle)
        }
    }
    if (results.hiddenCount > 0 && !state.showAll) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppDimens.s3),
            modifier = Modifier.padding(start = AppDimens.safeX, end = AppDimens.safeX, bottom = AppDimens.safeY),
        ) {
            Text(text = stringResource(R.string.where_hidden_count, results.hiddenCount, country), style = AppType.body, color = AppColors.inkMuted)
            ShowAllButton(requesterFor, focus, viewModel)
        }
    }
}

/**
 * Stanja dva reda kartica (N7). Novo stanje (na početak) za svaki nov skup rezultata ([resultsSeq]); pri prvom
 * crtanju ekrana red počinje od zapamćene kartice, da povratak sa E2 ima komponovanu karticu za fokus.
 */
private class RailStates(
    val suggestionKeys: List<String>,
    val titleKeys: List<String>,
    val suggestions: LazyListState,
    val titles: LazyListState,
) {
    private fun visible(state: LazyListState): IntRange? {
        val info = state.layoutInfo
        val items = info.visibleItemsInfo
        if (items.isEmpty()) return null
        val full = items.filter { it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset }
        val use = full.ifEmpty { items }
        return use.first().index..use.last().index
    }

    /** Gore/dole u red kartica: na vidljivu karticu tog reda (vidi [clampToVisible]). */
    fun redirect(grid: FocusGrid<String>, from: String, direction: Direction): String? {
        if (direction != Direction.UP && direction != Direction.DOWN) return null
        if (from !in grid) return null
        val to = grid.move(from, direction)
        return when (to) {
            in suggestionKeys -> clampToVisible(suggestionKeys, to, visible(suggestions))
            in titleKeys -> clampToVisible(titleKeys, to, visible(titles))
            else -> null
        }
    }
}

@Composable
private fun rememberRails(results: SearchPhase.Results?, resultsSeq: Long, remembered: String?): RailStates {
    val suggestionKeys = results?.suggestions.orEmpty().map { cardKey(SearchFocus.SUGGESTION, it.card) }
    val titleKeys = results?.titles.orEmpty().map { cardKey(SearchFocus.TITLE, it) }
    val firstSeq = remember { resultsSeq }
    val restore = remembered.takeIf { resultsSeq == firstSeq }
    val suggestions = remember(resultsSeq) { LazyListState(initialRailIndex(suggestionKeys, restore)) }
    val titles = remember(resultsSeq) { LazyListState(initialRailIndex(titleKeys, restore)) }
    return RailStates(suggestionKeys, titleKeys, suggestions, titles)
}

@Composable
private fun RailBlock(title: String, count: String?, keys: List<String>, listState: LazyListState, card: @Composable (Int) -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val padPx = with(LocalDensity.current) { AppDimens.safeX.toPx() }
    val spec = remember(padPx) { SafeZoneSpec(padPx) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(requester)
            .onFocusChanged { if (it.hasFocus) scope.launch { delay(1); requester.bringIntoView() } },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(AppDimens.s3),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(horizontal = AppDimens.safeX),
        ) {
            Text(text = title, style = AppType.label, color = AppColors.inkPrimary)
            count?.let { Text(text = it, style = AppType.label, color = AppColors.inkMuted) }
        }
        // N7: LazyRow komponuje i traži plakate samo za kartice koje se vide (i jednu koja viri), ne za svih ~26.
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(AppDimens.cardGap),
                contentPadding = PaddingValues(start = AppDimens.safeX, end = AppDimens.safeX, top = AppDimens.s4, bottom = AppDimens.safeY),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(count = keys.size, key = { keys[it] }) { i -> card(i) }
            }
        }
    }
}

/** Fokusirana kartica u redu ostaje unutar sigurne zone (DESIGN.md Layout v2): pomak samo koliko treba. */
private class SafeZoneSpec(private val pad: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val start = pad
        val end = containerSize - pad
        return when {
            offset < start -> offset - start
            offset + size > end -> offset + size - end
            else -> 0f
        }
    }
}

@Composable
private fun ColumnScope.Messages(
    state: SearchUiState,
    viewModel: SearchViewModel,
    country: String,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    onOpenKeys: (String) -> Unit,
) {
    when (val phase = state.phase) {
        SearchPhase.Idle -> Text(text = stringResource(R.string.search_try), style = AppType.body, color = AppColors.inkMuted)
        is SearchPhase.Loading -> Text(text = stringResource(R.string.search_searching, phase.text), style = AppType.body, color = AppColors.inkSecondary)
        is SearchPhase.Empty -> {
            phase.notice?.let { NoticeBanner(text = noticeText(it)) }
            Text(
                text = stringResource(if (phase.notice != null) R.string.search_no_titles_claude_down else R.string.search_no_titles, phase.text),
                style = AppType.body,
                color = AppColors.inkSecondary,
            )
        }
        is SearchPhase.NothingStreaming -> {
            phase.notice?.let { NoticeBanner(text = noticeText(it)) }
            Text(text = stringResource(R.string.where_nothing_streaming, phase.text, country), style = AppType.body, color = AppColors.inkSecondary)
            similarText(phase.similar, phase.notice, country)?.let {
                Text(text = it, style = AppType.body, color = AppColors.inkMuted)
            }
            ShowAllButton(requesterFor, focus, viewModel)
        }
        is SearchPhase.Failed -> {
            NoticeBanner(text = failureText(phase.failure))
            val keyProblem = phase.failure == SearchFailure.TMDB_KEY_MISSING || phase.failure == SearchFailure.TMDB_KEY_REJECTED
            if (keyProblem) {
                PrimaryButton(
                    text = stringResource(R.string.open_keys),
                    contentDescription = stringResource(R.string.open_keys),
                    focusRequester = requesterFor(SearchFocus.ERROR_KEYS),
                    onFocused = { focus(SearchFocus.ERROR_KEYS) },
                    onClick = { onOpenKeys(SearchFocus.ERROR_KEYS) },
                )
            } else {
                PrimaryButton(
                    text = stringResource(R.string.try_again),
                    contentDescription = stringResource(R.string.try_again),
                    focusRequester = requesterFor(SearchFocus.RETRY),
                    onFocused = { focus(SearchFocus.RETRY) },
                    onClick = viewModel::submit,
                )
            }
        }
        is SearchPhase.Results -> Unit
    }
}

@Composable
private fun ShowAllButton(requesterFor: (String) -> FocusRequester, focus: (String) -> Unit, viewModel: SearchViewModel) {
    SecondaryButton(
        text = stringResource(R.string.where_show_all),
        contentDescription = stringResource(R.string.where_show_all),
        focusRequester = requesterFor(SearchFocus.SHOW_ALL),
        onFocused = { focus(SearchFocus.SHOW_ALL) },
        onClick = viewModel::showAll,
    )
}

/** Zaglavlje v2: staklena traka upita sa lupom, „Type on phone“, Search i okruglo dugme Settings (zupčanik). */
@Composable
private fun QueryBar(
    state: SearchUiState,
    viewModel: SearchViewModel,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    onOpenSettings: (String) -> Unit,
    onOpenPhone: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AppDimens.s4),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = AppDimens.safeX),
    ) {
        TextInput(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = stringResource(R.string.search_placeholder),
            contentDescription = stringResource(R.string.search_field_description),
            focusRequester = requesterFor(SearchFocus.QUERY),
            onFocused = { focus(SearchFocus.QUERY) },
            onSubmit = viewModel::submit,
            leadingIcon = IconKind.SEARCH,
            modifier = Modifier.weight(1f),
        )
        // „Type on phone“ (Aleksandar #228): TV nema mikrofon, tastatura Philips aplikacije je blokirana.
        SecondaryButton(
            text = stringResource(R.string.search_phone),
            contentDescription = stringResource(R.string.search_phone_description),
            focusRequester = requesterFor(SearchFocus.PHONE),
            onFocused = { focus(SearchFocus.PHONE) },
            onClick = {
                onOpenPhone()
                viewModel.openPhoneInput()
            },
            icon = IconKind.PHONE,
        )
        SecondaryButton(
            text = stringResource(R.string.search_button),
            contentDescription = stringResource(R.string.search_button),
            focusRequester = requesterFor(SearchFocus.SEARCH),
            onFocused = { focus(SearchFocus.SEARCH) },
            onClick = viewModel::submit,
        )
        SecondaryButton(
            text = null,
            contentDescription = stringResource(R.string.search_settings),
            focusRequester = requesterFor(SearchFocus.SETTINGS),
            onFocused = { focus(SearchFocus.SETTINGS) },
            onClick = { onOpenSettings(SearchFocus.SETTINGS) },
            icon = IconKind.GEAR,
        )
    }
}

@Composable
private fun ResultCard(
    card: TitleCard,
    description: String,
    key: String,
    phase: SearchPhase.Results,
    installed: Set<ServiceId>,
    country: String,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    onOpen: (TitleCard, String) -> Unit,
) {
    // Gde se gleda (#200/#202): dostupnost je stigla zajedno sa rezultatom; bez nje (greška) kartica je bez značaka.
    val where = phase.availability[card.ref]?.let { CardWhereFormatter.summarize(it, installed) }
    val line = where?.let {
        when (val l = it.line) {
            is CardWhereLine.Streaming -> CardWhereFormatter.streamingText(l.names)
            CardWhereLine.RentBuy -> stringResource(R.string.where_rent_buy)
            CardWhereLine.NotStreaming -> stringResource(R.string.where_not_streaming, country)
        }
    }
    PosterCard(
        title = card.title,
        poster = posterPainter(card.posterPath),
        contentDescription = if (line != null) "$description. $line" else description,
        focusRequester = requesterFor(key),
        onFocused = { focus(key) },
        onClick = { onOpen(card, key) },
        logos = where?.logos.orEmpty(),
    )
}

/**
 * Priča 2.8: red ispod where_nothing_streaming dok „Similar“ nema kartica. Kad traka iznad već kaže da Claude
 * ne radi ([notice]), razlog se ne ponavlja.
 */
@Composable
private fun similarText(status: SimilarStatus, notice: SearchNotice?, country: String): String? = when (status) {
    SimilarStatus.NOT_ASKED -> null
    SimilarStatus.LOADING -> stringResource(R.string.similar_loading, country)
    SimilarStatus.NONE -> stringResource(R.string.similar_none, country)
    SimilarStatus.OFF -> if (notice == null) stringResource(R.string.similar_off) else null
    SimilarStatus.LIMIT -> if (notice == null) stringResource(R.string.notice_limit_reached) else null
    SimilarStatus.KEY -> if (notice == null) stringResource(R.string.notice_claude_key_missing) else null
    SimilarStatus.FAILED -> stringResource(R.string.similar_failed)
}

@Composable
private fun noticeText(notice: SearchNotice): String = stringResource(
    when (notice) {
        SearchNotice.CLAUDE_DOWN -> R.string.notice_claude_down
        SearchNotice.LIMIT_REACHED -> R.string.notice_limit_reached
        SearchNotice.LIMIT_OFF -> R.string.notice_limit_off
        SearchNotice.CLAUDE_KEY_MISSING -> R.string.notice_claude_key_missing
    },
)

@Composable
private fun failureText(failure: SearchFailure): String = stringResource(
    when (failure) {
        SearchFailure.NO_INTERNET -> R.string.error_no_internet
        SearchFailure.TMDB_DOWN -> R.string.error_tmdb_down
        SearchFailure.TMDB_KEY_MISSING -> R.string.error_tmdb_key_missing
        SearchFailure.TMDB_KEY_REJECTED -> R.string.error_tmdb_key_rejected
    },
)
