package rs.agoga.tvfinder.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import java.time.format.DateTimeFormatter
import java.util.Locale
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.domain.model.CheckOutcome
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.RegionSource
import rs.agoga.tvfinder.ui.search.countryName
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
    const val SELF_CHECK = "self_check"
    const val CHECK_AGAIN = "check_again"
    const val DIAG = "diag"
}

/** Limit je prvi (početni fokus, EXPERIENCE.md E4); levo/desno na njemu menja iznos, ne fokus. */
val SettingsGrid = settingsGrid(selfCheck = false, checkAgain = false, diag = false)

/**
 * Mreža fokusa prati redosled kartica na ekranu: predlozi, TV, samoprovera (5.5), usluge + „Check again“ (5.6),
 * dijagnostika (5.7, samo debug). Red postoji samo kad postoji i njegov element.
 */
fun settingsGrid(selfCheck: Boolean, checkAgain: Boolean, diag: Boolean) = FocusGrid(
    buildList {
        add(listOf(SettingsFocus.LIMIT))
        add(listOf(SettingsFocus.HAIKU, SettingsFocus.OPUS))
        add(listOf(SettingsFocus.KEYS))
        if (selfCheck) add(listOf(SettingsFocus.SELF_CHECK))
        if (checkAgain) add(listOf(SettingsFocus.CHECK_AGAIN))
        if (diag) add(listOf(SettingsFocus.DIAG))
    },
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

    val grid = remember(state.selfCheckAvailable, state.apps.isNotEmpty(), state.diagAvailable) {
        settingsGrid(selfCheck = state.selfCheckAvailable, checkAgain = state.apps.isNotEmpty(), diag = state.diagAvailable)
    }

    FocusHost(
        grid = grid,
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
        // v2 (#239, tačka 11): grupe na karticama `surface`, red 64 dp, naziv levo, vrednost desno; logo u podnožju.
        Column(
            verticalArrangement = Arrangement.spacedBy(AppDimens.s4),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            Text(text = stringResource(R.string.settings_title), style = AppType.headline, color = AppColors.inkPrimary)
            SettingsCard(stringResource(R.string.settings_group_suggestions)) {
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
                SettingRow(stringResource(R.string.settings_model)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s3)) {
                        ModelButton(ClaudeModels.HAIKU, R.string.settings_model_haiku, SettingsFocus.HAIKU, state.model, requesterFor, focus, viewModel)
                        ModelButton(ClaudeModels.OPUS, R.string.settings_model_opus, SettingsFocus.OPUS, state.model, requesterFor, focus, viewModel)
                    }
                }
            }
            SettingsCard(stringResource(R.string.settings_group_tv)) {
                (state.region ?: region)?.let { r ->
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
                SettingRow(stringResource(R.string.settings_keys)) {
                    SecondaryButton(
                        text = stringResource(R.string.settings_keys_value),
                        contentDescription = stringResource(R.string.settings_keys_description),
                        focusRequester = requesterFor(SettingsFocus.KEYS),
                        onFocused = { focus(SettingsFocus.KEYS) },
                        onClick = { onOpenKeys(SettingsFocus.KEYS) },
                    )
                }
            }
            if (state.selfCheckAvailable) {
                SelfCheckCard(state.selfCheck, requesterFor, focus, viewModel)
            }
            if (state.apps.isNotEmpty()) {
                AppsCard(state.apps, requesterFor, focus, viewModel)
            }
            if (state.diagAvailable) {
                DiagCard(state.diagOn, requesterFor, focus, viewModel)
            }
            Footer()
        }
    }
}

/**
 * Samoprovera (priča 5.5): redovi sa ishodom su IZNAD dugmeta, pa su vidljivi kad fokus (i skrol) stoji na dugmetu.
 * Ishod je samo OK, HTTP kod ili kratak razlog (nikad ključ, zaglavlje ni telo). Usluge su u kartici „Apps on this TV“,
 * koju samoprovera osvežava.
 */
@Composable
private fun SelfCheckCard(
    check: SelfCheckUi,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    viewModel: SettingsViewModel,
) {
    val report = (check as? SelfCheckUi.Done)?.report
    SettingsCard(stringResource(R.string.settings_group_check)) {
        SettingRow(stringResource(R.string.settings_check_tmdb)) { OutcomeText(check, report?.tmdb) }
        SettingRow(stringResource(R.string.settings_check_wikidata)) { OutcomeText(check, report?.wikidata) }
        SettingRow(stringResource(R.string.settings_selfcheck)) {
            val text = stringResource(
                if (check == SelfCheckUi.Running) R.string.settings_selfcheck_running else R.string.settings_selfcheck_run,
            )
            SecondaryButton(
                text = text,
                contentDescription = stringResource(R.string.settings_selfcheck_description),
                focusRequester = requesterFor(SettingsFocus.SELF_CHECK),
                onFocused = { focus(SettingsFocus.SELF_CHECK) },
                onClick = { viewModel.runSelfCheck() },
            )
        }
    }
}

@Composable
private fun OutcomeText(check: SelfCheckUi, outcome: CheckOutcome?) {
    val text = when {
        check == SelfCheckUi.Running -> stringResource(R.string.settings_selfcheck_running)
        outcome == null -> stringResource(R.string.settings_check_not_run)
        else -> when (outcome) {
            CheckOutcome.Ok -> stringResource(R.string.settings_check_ok)
            is CheckOutcome.Http -> stringResource(R.string.settings_check_http, outcome.code)
            CheckOutcome.NoKey -> stringResource(R.string.settings_check_no_key)
            CheckOutcome.KeyUnusable -> stringResource(R.string.settings_check_key_unusable)
            CheckOutcome.Timeout -> stringResource(R.string.settings_check_timeout)
            CheckOutcome.NoNetwork -> stringResource(R.string.settings_check_no_network)
            CheckOutcome.Unexpected -> stringResource(R.string.settings_check_unexpected)
        }
    }
    val color = when {
        outcome == null || check == SelfCheckUi.Running -> AppColors.inkMuted
        outcome == CheckOutcome.Ok -> AppColors.ok
        else -> AppColors.warn
    }
    Text(text = text, style = AppType.body, color = color)
}

/** „Apps on this TV“ i „Check again“ (priča 5.6): sve usluge iz kataloga, redom iz kataloga. */
@Composable
private fun AppsCard(
    apps: List<AppRow>,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    viewModel: SettingsViewModel,
) {
    SettingsCard(stringResource(R.string.settings_group_apps)) {
        apps.forEach { app ->
            SettingRow(app.name) {
                Text(
                    text = stringResource(if (app.installed) R.string.settings_app_installed else R.string.settings_app_not_installed),
                    style = AppType.body,
                    color = if (app.installed) AppColors.ok else AppColors.inkMuted,
                )
            }
        }
        SettingRow(stringResource(R.string.settings_check_again_row)) {
            SecondaryButton(
                text = stringResource(R.string.settings_check_again),
                contentDescription = stringResource(R.string.settings_check_again_description),
                focusRequester = requesterFor(SettingsFocus.CHECK_AGAIN),
                onFocused = { focus(SettingsFocus.CHECK_AGAIN) },
                onClick = { viewModel.checkAgain() },
            )
        }
    }
}

/** Dijagnostička zastavica (priča 5.7): kartica postoji samo u debug buildu; release je nema. */
@Composable
private fun DiagCard(
    on: Boolean,
    requesterFor: (String) -> FocusRequester,
    focus: (String) -> Unit,
    viewModel: SettingsViewModel,
) {
    SettingsCard(stringResource(R.string.settings_group_debug)) {
        SettingRow(stringResource(R.string.settings_diag)) {
            val value = stringResource(if (on) R.string.settings_diag_on else R.string.settings_diag_off)
            SecondaryButton(
                text = value,
                contentDescription = stringResource(R.string.settings_diag_description, value),
                focusRequester = requesterFor(SettingsFocus.DIAG),
                onFocused = { focus(SettingsFocus.DIAG) },
                onClick = { viewModel.toggleDiag() },
            )
        }
    }
}

/** Kartica grupe (v2): `surface`, zaobljenje 16 dp, naslov grupe u `label`. */
@Composable
private fun SettingsCard(title: String, rows: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .width(AppDimens.settingsCardWidth)
            .background(AppColors.surface, RoundedCornerShape(AppDimens.roundedLg))
            .padding(horizontal = AppDimens.s5, vertical = AppDimens.s3),
    ) {
        Text(text = title, style = AppType.label, color = AppColors.inkMuted, modifier = Modifier.padding(vertical = AppDimens.s1))
        rows()
    }
}

/** Red 64 dp (v2): naziv levo u `ink-secondary`, vrednost desno u `ink-primary`. */
@Composable
private fun SettingRow(label: String, content: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = AppDimens.settingsRowHeight),
    ) {
        Text(text = label, style = AppType.body, color = AppColors.inkSecondary, modifier = Modifier.weight(1f))
        content()
    }
}

/** Podnožje (BRAND.md 3): beli Agoga wordmark 20 dp na crnoj pločici, TMDB napomena i verzija. Nije fokusabilno. */
@Composable
private fun Footer() {
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(AppDimens.s4),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = AppDimens.s2),
    ) {
        Box(modifier = Modifier.background(AppColors.logoTile, RoundedCornerShape(AppDimens.roundedSm)).padding(AppDimens.s2)) {
            Image(
                painter = painterResource(R.drawable.logo_agoga),
                contentDescription = stringResource(R.string.settings_logo_description),
                contentScale = ContentScale.FillHeight,
                modifier = Modifier.height(AppDimens.settingsLogoHeight),
            )
        }
        Text(text = stringResource(R.string.settings_version, version), style = AppType.caption, color = AppColors.inkMuted)
        Spacer(Modifier.width(AppDimens.s2))
    }
    Text(text = stringResource(R.string.tmdb_attribution), style = AppType.caption, color = AppColors.inkMuted)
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
    // v2: oba izbora su ista staklena dugmad (ista veličina slova); izabran model nosi reč „selected“.
    SecondaryButton(
        text = shown,
        contentDescription = shown,
        focusRequester = requesterFor(key),
        onFocused = { focus(key) },
        onClick = { viewModel.selectModel(model) },
    )
}
