package rs.agoga.tvfinder.ui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.BrushPainter
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.ui.components.PosterCard
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.SecondaryButton
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

/** Elementi ekrana za probu (priča 0.3). */
enum class ShowcaseFocus { PRIMARY, SECONDARY, POSTER, NO_POSTER }

/**
 * Redosled fokusa ekrana za probu: red dugmadi, ispod red kartica. Početni fokus je prvo dugme.
 * Pod JVM testom (ShowcaseFocusTest).
 */
val ShowcaseGrid = FocusGrid(
    listOf(
        listOf(ShowcaseFocus.PRIMARY, ShowcaseFocus.SECONDARY),
        listOf(ShowcaseFocus.POSTER, ShowcaseFocus.NO_POSTER),
    ),
)

/**
 * Ekran za probu iz 0.3: `button-primary`, `button-secondary`, kartica sa plakatom i kartica bez plakata.
 * Svaki element otvara drugi ekran ([onOpen] sa ključem elementa), da se proveri Back i pamćenje fokusa.
 */
@Composable
fun ShowcaseScreen(
    rememberedFocus: String?,
    onFocusChanged: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    val remembered = ShowcaseFocus.entries.firstOrNull { it.name == rememberedFocus }
    val poster = BrushPainter(Brush.verticalGradient(listOf(AppColors.showcasePosterTop, AppColors.showcasePosterBottom)))
    val series = stringResource(R.string.type_series)
    val movie = stringResource(R.string.type_movie)
    val darkTitle = stringResource(R.string.showcase_card_poster_title)
    val darkYear = stringResource(R.string.showcase_card_poster_year)
    val cohTitle = stringResource(R.string.showcase_card_no_poster_title)
    val cohYear = stringResource(R.string.showcase_card_no_poster_year)

    FocusHost(
        grid = ShowcaseGrid,
        remembered = remembered,
        modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
    ) { requesterFor, focused ->
        val focus: (ShowcaseFocus) -> Unit = { key ->
            focused(key)
            onFocusChanged(key.name)
        }
        Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s6)) {
            Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s2)) {
                Text(text = stringResource(R.string.showcase_title), style = AppType.headline, color = AppColors.inkPrimary)
                Text(text = stringResource(R.string.showcase_hint), style = AppType.body, color = AppColors.inkSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                PrimaryButton(
                    text = stringResource(R.string.showcase_primary),
                    contentDescription = stringResource(R.string.showcase_primary),
                    focusRequester = requesterFor(ShowcaseFocus.PRIMARY),
                    onFocused = { focus(ShowcaseFocus.PRIMARY) },
                    onClick = { onOpen(ShowcaseFocus.PRIMARY.name) },
                )
                SecondaryButton(
                    text = stringResource(R.string.showcase_secondary),
                    contentDescription = stringResource(R.string.showcase_secondary),
                    focusRequester = requesterFor(ShowcaseFocus.SECONDARY),
                    onFocused = { focus(ShowcaseFocus.SECONDARY) },
                    onClick = { onOpen(ShowcaseFocus.SECONDARY.name) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                PosterCard(
                    title = darkTitle,
                    yearAndType = stringResource(R.string.poster_year_type, darkYear, series),
                    poster = poster,
                    contentDescription = stringResource(R.string.poster_card_description, darkTitle, darkYear, series),
                    focusRequester = requesterFor(ShowcaseFocus.POSTER),
                    onFocused = { focus(ShowcaseFocus.POSTER) },
                    onClick = { onOpen(ShowcaseFocus.POSTER.name) },
                )
                PosterCard(
                    title = cohTitle,
                    yearAndType = stringResource(R.string.poster_year_type, cohYear, movie),
                    poster = null,
                    contentDescription = stringResource(R.string.poster_card_description, cohTitle, cohYear, movie),
                    focusRequester = requesterFor(ShowcaseFocus.NO_POSTER),
                    onFocused = { focus(ShowcaseFocus.NO_POSTER) },
                    onClick = { onOpen(ShowcaseFocus.NO_POSTER.name) },
                )
            }
        }
    }
}
