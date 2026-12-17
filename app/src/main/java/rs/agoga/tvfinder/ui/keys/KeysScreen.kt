package rs.agoga.tvfinder.ui.keys

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.StatusDot
import rs.agoga.tvfinder.ui.components.TextInput
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

private const val TMDB = "tmdb"
private const val ANTHROPIC = "anthropic"
private const val SAVE = "save"
private val KeysGrid = FocusGrid(listOf(listOf(TMDB), listOf(ANTHROPIC), listOf(SAVE)))

/** Ekran Keys (AD-1). Polja kriju tekst; stanje pokazuje najviše poslednja 4 znaka. */
@Composable
fun KeysScreen(viewModel: KeysViewModel, rememberedFocus: String?, onFocusChanged: (String) -> Unit) {
    val state by viewModel.state.collectAsState()
    FocusHost(
        grid = KeysGrid,
        remembered = rememberedFocus,
        modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
    ) { requesterFor, focused ->
        val focus: (String) -> Unit = { key ->
            focused(key)
            onFocusChanged(key)
        }
        Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s5)) {
            Text(text = stringResource(R.string.keys_title), style = AppType.headline, color = AppColors.inkPrimary)
            Text(text = stringResource(R.string.keys_hint), style = AppType.body, color = AppColors.inkSecondary)
            // v2 (#239, tačka 11): ključevi na kartici `surface` (zaobljenje 16 dp), stanje kao tačka + reč.
            Column(
                verticalArrangement = Arrangement.spacedBy(AppDimens.s4),
                modifier = Modifier
                    .background(AppColors.surface, RoundedCornerShape(AppDimens.roundedLg))
                    .padding(horizontal = AppDimens.s5, vertical = AppDimens.s4),
            ) {
                for ((which, key) in listOf(KeyKind.TMDB to TMDB, KeyKind.ANTHROPIC to ANTHROPIC)) {
                    val label = stringResource(if (which == KeyKind.TMDB) R.string.keys_tmdb else R.string.keys_anthropic)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AppDimens.s4),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.heightIn(min = AppDimens.settingsRowHeight),
                    ) {
                        Column(modifier = Modifier.width(AppDimens.textFieldWidth / 2)) {
                            Text(text = label, style = AppType.body, color = AppColors.inkSecondary)
                            KeyStateText(state.status[which])
                            if (which in state.incomplete) {
                                Text(text = stringResource(R.string.keys_incomplete), style = AppType.label, color = AppColors.error)
                            }
                        }
                        TextInput(
                            value = if (which == KeyKind.TMDB) state.tmdbInput else state.anthropicInput,
                            onValueChange = { viewModel.onInput(which, it) },
                            placeholder = stringResource(R.string.keys_field_placeholder),
                            contentDescription = stringResource(R.string.keys_field_description, label),
                            focusRequester = requesterFor(key),
                            onFocused = { focus(key) },
                            onSubmit = viewModel::save,
                            secret = true,
                            maxLength = KeysViewModel.MAX_KEY,
                            style = AppType.body,
                            modifier = Modifier.width(AppDimens.textFieldWidth),
                        )
                    }
                }
            }
            PrimaryButton(
                text = stringResource(R.string.keys_save),
                contentDescription = stringResource(R.string.keys_save),
                focusRequester = requesterFor(SAVE),
                onFocused = { focus(SAVE) },
                onClick = viewModel::save,
            )
        }
    }
}

@Composable
private fun KeyStateText(state: KeyState?) {
    val (text, color) = when (state ?: KeyState.Missing) {
        KeyState.Missing -> stringResource(R.string.keys_state_missing) to AppColors.error
        is KeyState.Saved -> stringResource(R.string.keys_state_saved, (state as KeyState.Saved).last4) to AppColors.ok
        is KeyState.Rejected -> stringResource(R.string.keys_state_rejected) to AppColors.error
    }
    Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s2), verticalAlignment = Alignment.CenterVertically) {
        StatusDot(color = color)
        Text(text = text, style = AppType.label, color = AppColors.inkPrimary)
    }
}
