package rs.agoga.tvfinder.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import java.time.format.DateTimeFormatter
import java.util.Locale
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.RegionSource
import rs.agoga.tvfinder.ui.search.countryName
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.SecondaryButton
import rs.agoga.tvfinder.ui.focus.Direction
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

object SettingsFocus {
    const val LIMIT = "limit"
    const val HAIKU = "model_haiku"
    const val OPUS = "model_opus"
    const val KEYS = "keys"
}

/** Limit je prvi (početni fokus, EXPERIENCE.md E4); levo/desno na njemu menja iznos, ne fokus. */
val SettingsGrid = FocusGrid(
    listOf(
        listOf(SettingsFocus.LIMIT),
        listOf(SettingsFocus.HAIKU, SettingsFocus.OPUS),
        listOf(SettingsFocus.KEYS),
    ),
)

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    rememberedFocus: String?,
    onFocusChanged: (String) -> Unit,
    onOpenKeys: (String) -> Unit,
    /** Region TV-a (#202), samo za čitanje: određuje se sam, ne kuca se. */
    region: DetectedRegion? = null,
) {
    val state by viewModel.state.collectAsState()
    val limitText = state.limitUsd?.let { SettingsViewModel.usd(it * 1_000_000L) } ?: stringResource(R.string.settings_limit_off)
    val spent = SettingsViewModel.usd(state.spentMicros)
    val usedText = when {
        state.limitReached -> stringResource(
            R.string.settings_limit_reached,
            (state.resetsOn ?: java.time.LocalDate.now().withDayOfMonth(1).plusMonths(1)).format(DateTimeFormatter.ofPattern("MMMM d", Locale.US)),
        )
        state.limitUsd == null -> stringResource(R.string.settings_used_off, spent)
        else -> stringResource(R.string.settings_used_value, spent, limitText)
    }

    FocusHost(
        grid = SettingsGrid,
        remembered = rememberedFocus,
        onArrow = { key, dir ->
            if (key == SettingsFocus.LIMIT && (dir == Direction.LEFT || dir == Direction.RIGHT)) {
                viewModel.stepLimit(up = dir == Direction.RIGHT)
                true
            } else {
                false
            }
        },
        modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
    ) { requesterFor, focused ->
        val focus: (String) -> Unit = { key ->
            focused(key)
            onFocusChanged(key)
        }
        Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s5)) {
            Text(text = stringResource(R.string.settings_title), style = AppType.headline, color = AppColors.inkPrimary)
            SettingRow(stringResource(R.string.settings_limit)) {
                val value = stringResource(R.string.settings_limit_value, limitText)
                SecondaryButton(
                    text = value,
                    contentDescription = stringResource(R.string.settings_limit_description, limitText),
                    focusRequester = requesterFor(SettingsFocus.LIMIT),
                    onFocused = { focus(SettingsFocus.LIMIT) },
                    onClick = {},
                )
            }
            SettingRow(stringResource(R.string.settings_used)) {
                Text(text = usedText, style = AppType.body, color = if (state.limitReached) AppColors.warn else AppColors.inkPrimary)
            }
            region?.let { r ->
                SettingRow(stringResource(R.string.settings_region)) {
                    val name = countryName(r)
                    val res = when (r.source) {
                        RegionSource.TIME_ZONE -> R.string.settings_region_value_zone
                        RegionSource.LOCALE -> R.string.settings_region_value_locale
                        RegionSource.DEFAULT -> R.string.settings_region_value_default
                    }
                    Text(text = stringResource(res, name), style = AppType.body, color = AppColors.inkPrimary)
                }
            }
            SettingRow(stringResource(R.string.settings_model)) {
                Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                    ModelButton(ClaudeModels.HAIKU, R.string.settings_model_haiku, SettingsFocus.HAIKU, state.model, requesterFor, focus, viewModel)
                    ModelButton(ClaudeModels.OPUS, R.string.settings_model_opus, SettingsFocus.OPUS, state.model, requesterFor, focus, viewModel)
                }
            }
            SecondaryButton(
                text = stringResource(R.string.settings_keys),
                contentDescription = stringResource(R.string.settings_keys_description),
                focusRequester = requesterFor(SettingsFocus.KEYS),
                onFocused = { focus(SettingsFocus.KEYS) },
                onClick = { onOpenKeys(SettingsFocus.KEYS) },
            )
            Text(text = stringResource(R.string.tmdb_attribution), style = AppType.caption, color = AppColors.inkMuted)
        }
    }
}

@Composable
private fun SettingRow(label: String, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = AppType.body, color = AppColors.inkSecondary, modifier = Modifier.width(AppDimens.textFieldWidth / 2))
        content()
    }
}

@Composable
private fun ModelButton(
    model: String,
    labelRes: Int,
    key: String,
    selected: String,
    requesterFor: (String) -> androidx.compose.ui.focus.FocusRequester,
    focus: (String) -> Unit,
    viewModel: SettingsViewModel,
) {
    val label = stringResource(labelRes)
    val shown = if (model == selected) stringResource(R.string.settings_model_selected, label) else label
    if (model == selected) {
        PrimaryButton(
            text = shown,
            contentDescription = shown,
            focusRequester = requesterFor(key),
            onFocused = { focus(key) },
            onClick = { viewModel.selectModel(model) },
        )
    } else {
        SecondaryButton(
            text = shown,
            contentDescription = shown,
            focusRequester = requesterFor(key),
            onFocused = { focus(key) },
            onClick = { viewModel.selectModel(model) },
        )
    }
}
