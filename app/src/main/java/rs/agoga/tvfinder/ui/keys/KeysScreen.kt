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
import rs.agoga.tvfinder.ui.components.SecondaryButton
import rs.agoga.tvfinder.ui.components.StatusDot
import rs.agoga.tvfinder.ui.components.TextInput
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.domain.model.KeyCheckResult
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

private const val TMDB = "tmdb"
private const val ANTHROPIC = "anthropic"
private const val SAVE = "save"
private const val CHECK = "_check"
private const val REMOVE = "_remove"

/** Recenzent M1: potvrda brisanja ostaje samo dok je fokus baš na naoružanom dugmetu. Čist Kotlin, pod JVM testom. */
fun keepsRemoveConfirm(focusedKey: String, armed: KeyKind?): Boolean =
    armed != null && focusedKey == (if (armed == KeyKind.TMDB) TMDB else ANTHROPIC) + REMOVE

/** Ključ fokusa dugmeta Remove (za testove). */
fun removeKey(kind: KeyKind): String = (if (kind == KeyKind.TMDB) TMDB else ANTHROPIC) + REMOVE

/** 5.6: u redu ključa polje, pa Check, pa Remove; dole/gore ostaje u istoj koloni (polje -> polje -> Save). */
private val KeysGrid = FocusGrid(
    listOf(
        listOf(TMDB, TMDB + CHECK, TMDB + REMOVE),
        listOf(ANTHROPIC, ANTHROPIC + CHECK, ANTHROPIC + REMOVE),
        listOf(SAVE),
    ),
)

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
            // Potvrda brisanja važi samo dok je fokus na tom dugmetu.
            // Recenzent M1: važi samo za naoružano dugme; prelaz na Remove drugog ključa takođe poništava potvrdu.
            if (!keepsRemoveConfirm(key, viewModel.state.value.confirmRemove)) viewModel.cancelRemove()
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
                            state.checks[which]?.let { KeyCheckText(it) }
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
                            modifier = Modifier.width(AppDimens.textFieldWidth / 2),
                        )
                        SecondaryButton(
                            text = stringResource(R.string.keys_check),
                            contentDescription = stringResource(R.string.keys_check_description, label),
                            focusRequester = requesterFor(key + CHECK),
                            onFocused = { focus(key + CHECK) },
                            onClick = { viewModel.check(which) },
                        )
                        val confirming = state.confirmRemove == which
                        SecondaryButton(
                            text = stringResource(if (confirming) R.string.keys_remove_confirm else R.string.keys_remove),
                            contentDescription = stringResource(
                                if (confirming) R.string.keys_remove_confirm_description else R.string.keys_remove_description,
                                label,
                            ),
                            focusRequester = requesterFor(key + REMOVE),
                            onFocused = { focus(key + REMOVE) },
                            onClick = { viewModel.remove(which) },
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

@Composable
private fun KeyCheckText(check: KeyCheckUi) {
    val (text, color) = when (check) {
        KeyCheckUi.Checking -> stringResource(R.string.keys_check_running) to AppColors.inkSecondary
        is KeyCheckUi.Done -> when (check.result) {
            KeyCheckResult.OK -> stringResource(R.string.keys_check_ok) to AppColors.ok
            KeyCheckResult.REJECTED -> stringResource(R.string.keys_check_rejected) to AppColors.error
            KeyCheckResult.NOT_SET -> stringResource(R.string.keys_check_not_set) to AppColors.warn
            KeyCheckResult.NETWORK -> stringResource(R.string.keys_check_network) to AppColors.warn
            KeyCheckResult.SERVICE -> stringResource(R.string.keys_check_service) to AppColors.warn
            KeyCheckResult.LIMIT_OFF -> stringResource(R.string.keys_check_limit_off) to AppColors.warn
            KeyCheckResult.LIMIT_REACHED -> stringResource(R.string.keys_check_limit_reached) to AppColors.warn
        }
    }
    Text(text = text, style = AppType.label, color = color)
}
