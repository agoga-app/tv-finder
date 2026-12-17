package rs.agoga.tvfinder.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.ui.components.NoticeBanner
import rs.agoga.tvfinder.ui.components.PosterCard
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.SecondaryButton
import rs.agoga.tvfinder.ui.components.TextInput
import rs.agoga.tvfinder.ui.components.cardDescription
import rs.agoga.tvfinder.ui.components.cardKey
import rs.agoga.tvfinder.ui.components.posterPainter
import rs.agoga.tvfinder.ui.components.yearAndType
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.ui.focus.FocusTarget
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.usecase.CardWhereFormatter
import rs.agoga.tvfinder.domain.usecase.CardWhereLine
import rs.agoga.tvfinder.ui.focus.Direction
import java.util.Locale
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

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
    const val COLUMNS = 6
}

/** Redovi fokusa E1 iz stanja (čist Kotlin, pod JVM testom). */
fun searchRows(state: SearchUiState): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    if (state.keysMissing) rows += listOf(SearchFocus.OPEN_KEYS)
    rows += listOf(SearchFocus.QUERY, SearchFocus.PHONE, SearchFocus.SEARCH, SearchFocus.SETTINGS)
    when (val phase = state.phase) {
        is SearchPhase.Results -> {
            if (phase.suggestions.isNotEmpty()) rows += phase.suggestions.map { cardKey(SearchFocus.SUGGESTION, it.card) }
            phase.titles.map { cardKey(SearchFocus.TITLE, it) }.chunked(SearchFocus.COLUMNS).forEach { rows += it }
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

/** Zaglavlje (keys + traka upita) je fiksno; sve ispod je oblast rezultata koja se skroluje (#200). */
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

/** Back na E1 (#200): ako ima rezultata (ili poruke) i fokus nije u polju upita, prvi Back vraća fokus u polje. */
fun searchConsumesBack(state: SearchUiState, focusedKey: String?): Boolean =
    focusedKey != SearchFocus.QUERY && state.phase !is SearchPhase.Idle && state.phase !is SearchPhase.Loading

/** Ime zemlje za poruke, npr. "Serbia" (#202). */
fun countryName(region: DetectedRegion): String =
    runCatching { Locale.Builder().setRegion(region.code).build().getDisplayCountry(Locale.ENGLISH) }.getOrNull()
        ?.ifBlank { null } ?: region.code

/** Prvi rezultat (predlog, pa naslov): tu ide fokus kad stignu rezultati upita. */
fun firstResultKey(state: SearchUiState): String? = (state.phase as? SearchPhase.Results)?.let { r ->
    r.suggestions.firstOrNull()?.let { cardKey(SearchFocus.SUGGESTION, it.card) } ?: r.titles.firstOrNull()?.let { cardKey(SearchFocus.TITLE, it) }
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
    val state by viewModel.state.collectAsState()
    val grid = searchGrid(state)
    var focusedKey by remember { mutableStateOf(rememberedFocus) }
    val country = countryName(viewModel.region)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    // Zahtevi za pomeranje fokusa: prvi rezultat posle upita (EXPERIENCE.md E1) i polje upita posle Back-a (#200).
    var targetSeq by remember { mutableLongStateOf(0L) }
    var target by remember { mutableStateOf<FocusTarget<String>?>(null) }
    val firstKey = if (state.focusFirstResult) firstResultKey(state) else null
    LaunchedEffect(firstKey, state.resultsSeq) {
        if (firstKey != null) {
            target = FocusTarget(firstKey, ++targetSeq)
            viewModel.firstResultFocused()
        }
    }

    // Otvoren QR ekran troši Back i zatvara se (0.8-pilot).
    val consumesBack = state.phone != null || searchConsumesBack(state, focusedKey)
    val backToQuery by rememberUpdatedState {
        if (state.phone != null) viewModel.dismissPhoneInput() else target = FocusTarget(SearchFocus.QUERY, ++targetSeq)
    }
    DisposableEffect(consumesBack) {
        onRootBack(if (consumesBack) ({ backToQuery() }) else null)
        onDispose { onRootBack(null) }
    }

    state.phone?.let { phone ->
        PhoneInputOverlay(phone = phone, onClose = viewModel::dismissPhoneInput)
        return
    }

    FocusHost(
        grid = grid,
        remembered = rememberedFocus,
        focusTarget = target,
        redirect = { from, direction -> searchRedirect(state, from, direction) },
        modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
    ) { requesterFor, focused ->
        val focus: (String) -> Unit = { key ->
            focused(key)
            focusedKey = key
            onFocusChanged(key)
            // Povratak u zaglavlje vraća i rezultate na vrh, da se vidi naslov „Titles“.
            if (isHeaderKey(key)) scope.launch { scroll.animateScrollTo(0) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s5), modifier = Modifier.fillMaxSize()) {
            // Zaglavlje je fiksno (#200): nikad ne skroluje; skroluje se samo oblast rezultata ispod.
            if (state.keysMissing) {
                Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4), verticalAlignment = Alignment.CenterVertically) {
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
            Column(
                verticalArrangement = Arrangement.spacedBy(AppDimens.s5),
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
            ) {
                ResultsArea(state, viewModel, country, focusedKey, requesterFor, focus, onOpenTitle, onOpenKeys)
            }
        }
    }
}

@Composable
private fun ColumnScope.ResultsArea(
    state: SearchUiState,
    viewModel: SearchViewModel,
    country: String,
    focusedKey: String?,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    onOpenTitle: (TitleCard, String) -> Unit,
    onOpenKeys: (String) -> Unit,
) {
    when (val phase = state.phase) {
        SearchPhase.Idle -> Text(text = stringResource(R.string.search_try), style = AppType.body, color = AppColors.inkMuted)
        is SearchPhase.Loading -> Text(
            text = stringResource(R.string.search_searching, phase.text),
            style = AppType.body,
            color = AppColors.inkSecondary,
        )
        is SearchPhase.Empty -> {
            phase.notice?.let { NoticeBanner(text = noticeText(it)) }
            Text(
                text = stringResource(
                    if (phase.notice != null) R.string.search_no_titles_claude_down else R.string.search_no_titles,
                    phase.text,
                ),
                style = AppType.body,
                color = AppColors.inkSecondary,
            )
        }
        is SearchPhase.NothingStreaming -> {
            phase.notice?.let { NoticeBanner(text = noticeText(it)) }
            Text(text = stringResource(R.string.where_nothing_streaming, phase.text, country), style = AppType.body, color = AppColors.inkSecondary)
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
        is SearchPhase.Results -> {
            val card: @Composable (TitleCard, String, String) -> Unit = { c, description, key ->
                ResultCard(c, description, key, phase, state.installed, country, requesterFor, focus, onOpenTitle)
            }
            phase.notice?.let { NoticeBanner(text = noticeText(it)) }
            if (phase.suggestions.isNotEmpty()) {
                Text(text = stringResource(R.string.search_suggestions_header), style = AppType.title, color = AppColors.inkPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                    phase.suggestions.forEach { s ->
                        card(
                            s.card,
                            stringResource(R.string.search_suggestion_description, cardDescription(s.card), s.reason),
                            cardKey(SearchFocus.SUGGESTION, s.card),
                        )
                    }
                }
                val reason = phase.suggestions.firstOrNull { cardKey(SearchFocus.SUGGESTION, it.card) == focusedKey }?.reason
                    ?: phase.suggestions.first().reason
                Text(text = stringResource(R.string.search_reason, reason), style = AppType.body, color = AppColors.inkSecondary)
            } else if (phase.claudePending) {
                Text(text = stringResource(R.string.search_finding_suggestions), style = AppType.body, color = AppColors.inkMuted)
            }
            if (phase.titles.isNotEmpty()) {
                Text(text = stringResource(R.string.search_titles_header), style = AppType.title, color = AppColors.inkPrimary)
                phase.titles.chunked(SearchFocus.COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                        row.forEach { c -> card(c, cardDescription(c), cardKey(SearchFocus.TITLE, c)) }
                    }
                }
            }
            if (phase.hiddenCount > 0 && !state.showAll) {
                Text(text = stringResource(R.string.where_hidden_count, phase.hiddenCount, country), style = AppType.body, color = AppColors.inkMuted)
                ShowAllButton(requesterFor, focus, viewModel)
            }
        }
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

@Composable
private fun QueryBar(
    state: SearchUiState,
    viewModel: SearchViewModel,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    onOpenSettings: (String) -> Unit,
    onOpenPhone: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4), verticalAlignment = Alignment.CenterVertically) {
        TextInput(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = stringResource(R.string.search_placeholder),
            contentDescription = stringResource(R.string.search_field_description),
            focusRequester = requesterFor(SearchFocus.QUERY),
            onFocused = { focus(SearchFocus.QUERY) },
            onSubmit = viewModel::submit,
            modifier = Modifier.width(AppDimens.textFieldWidth),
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
        )
        PrimaryButton(
            text = stringResource(R.string.search_button),
            contentDescription = stringResource(R.string.search_button),
            focusRequester = requesterFor(SearchFocus.SEARCH),
            onFocused = { focus(SearchFocus.SEARCH) },
            onClick = viewModel::submit,
        )
        SecondaryButton(
            text = stringResource(R.string.search_settings),
            contentDescription = stringResource(R.string.search_settings),
            focusRequester = requesterFor(SearchFocus.SETTINGS),
            onFocused = { focus(SearchFocus.SETTINGS) },
            onClick = { onOpenSettings(SearchFocus.SETTINGS) },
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
    // Gde se gleda (#200/#202): dostupnost je stigla zajedno sa rezultatom; bez nje (greška) kartica ostaje bez reda.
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
        yearAndType = yearAndType(card),
        poster = posterPainter(card.posterPath),
        contentDescription = if (line != null) "$description. $line" else description,
        focusRequester = requesterFor(key),
        onFocused = { focus(key) },
        onClick = { onOpen(card, key) },
        logos = where?.logos.orEmpty(),
        whereLine = line,
        whereLoadingText = "",
    )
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
