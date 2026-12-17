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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

/** Ključevi fokusa na E1 koji nisu kartice. */
object SearchFocus {
    const val OPEN_KEYS = "open_keys"
    const val QUERY = "query"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val RETRY = "retry"
    const val ERROR_KEYS = "error_keys"
    const val SUGGESTION = "s"
    const val TITLE = "t"
    const val COLUMNS = 6
}

/** Redosled fokusa E1 iz stanja (čist Kotlin, pod JVM testom). */
fun searchGrid(state: SearchUiState): FocusGrid<String> {
    val rows = mutableListOf<List<String>>()
    if (state.keysMissing) rows += listOf(SearchFocus.OPEN_KEYS)
    rows += listOf(SearchFocus.QUERY, SearchFocus.SEARCH, SearchFocus.SETTINGS)
    when (val phase = state.phase) {
        is SearchPhase.Results -> {
            if (phase.suggestions.isNotEmpty()) rows += phase.suggestions.map { cardKey(SearchFocus.SUGGESTION, it.card) }
            phase.titles.map { cardKey(SearchFocus.TITLE, it) }.chunked(SearchFocus.COLUMNS).forEach { rows += it }
        }
        is SearchPhase.Failed -> rows += listOf(
            if (phase.failure == SearchFailure.TMDB_KEY_MISSING || phase.failure == SearchFailure.TMDB_KEY_REJECTED) {
                SearchFocus.ERROR_KEYS
            } else {
                SearchFocus.RETRY
            },
        )
        else -> Unit
    }
    return FocusGrid(rows)
}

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
) {
    val state by viewModel.state.collectAsState()
    val grid = searchGrid(state)
    var focusedKey by remember { mutableStateOf(rememberedFocus) }
    // Kad stignu rezultati potvrđenog upita, fokus ide na prvu karticu (EXPERIENCE.md E1), jednom po upitu.
    val target = if (state.focusFirstResult) firstResultKey(state)?.let { FocusTarget(it, state.resultsSeq) } else null
    LaunchedEffect(target) { if (target != null) viewModel.firstResultFocused() }

    FocusHost(
        grid = grid,
        remembered = rememberedFocus,
        focusTarget = target,
        modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
    ) { requesterFor, focused ->
        val focus: (String) -> Unit = { key ->
            focused(key)
            focusedKey = key
            onFocusChanged(key)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(AppDimens.s5),
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        ) {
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
            QueryBar(state, viewModel, requesterFor, focus, onOpenSettings)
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
                    phase.notice?.let { NoticeBanner(text = noticeText(it)) }
                    if (phase.suggestions.isNotEmpty()) {
                        Text(text = stringResource(R.string.search_suggestions_header), style = AppType.title, color = AppColors.inkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                            phase.suggestions.forEach { s ->
                                val key = cardKey(SearchFocus.SUGGESTION, s.card)
                                ResultCard(
                                    card = s.card,
                                    description = stringResource(R.string.search_suggestion_description, cardDescription(s.card), s.reason),
                                    key = key,
                                    requesterFor = requesterFor,
                                    focus = focus,
                                    onOpen = onOpenTitle,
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
                                row.forEach { card ->
                                    ResultCard(
                                        card = card,
                                        description = cardDescription(card),
                                        key = cardKey(SearchFocus.TITLE, card),
                                        requesterFor = requesterFor,
                                        focus = focus,
                                        onOpen = onOpenTitle,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueryBar(
    state: SearchUiState,
    viewModel: SearchViewModel,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    onOpenSettings: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4), verticalAlignment = Alignment.CenterVertically) {
        // Glas je kasniji odsečak (Boby #188): dugme se vidi, ali nije fokusabilno.
        Column {
            Text(text = stringResource(R.string.search_speak), style = AppType.title, color = AppColors.inkMuted)
            Text(text = stringResource(R.string.search_voice_soon), style = AppType.caption, color = AppColors.inkMuted)
        }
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
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    onOpen: (TitleCard, String) -> Unit,
) {
    PosterCard(
        title = card.title,
        yearAndType = yearAndType(card),
        poster = posterPainter(card.posterPath),
        contentDescription = description,
        focusRequester = requesterFor(key),
        onFocused = { focus(key) },
        onClick = { onOpen(card, key) },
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
