package rs.agoga.tvfinder.ui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

enum class ShowcaseDetailFocus { BACK }

val ShowcaseDetailGrid = FocusGrid(listOf(listOf(ShowcaseDetailFocus.BACK)))

/** Drugi ekran na steku (0.3): kaže sa kog elementa se došlo; Back ili dugme Back vraćaju na probu. */
@Composable
fun ShowcaseDetailScreen(item: String, onBack: () -> Unit) {
    val itemName = when (item) {
        ShowcaseFocus.PRIMARY.name -> stringResource(R.string.showcase_primary)
        ShowcaseFocus.SECONDARY.name -> stringResource(R.string.showcase_secondary)
        ShowcaseFocus.POSTER.name -> stringResource(R.string.showcase_card_poster_title)
        else -> stringResource(R.string.showcase_card_no_poster_title)
    }
    FocusHost(
        grid = ShowcaseDetailGrid,
        remembered = null,
        modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
    ) { requesterFor, focused ->
        Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s6)) {
            Text(text = stringResource(R.string.showcase_detail_opened, itemName), style = AppType.headline, color = AppColors.inkPrimary)
            PrimaryButton(
                text = stringResource(R.string.showcase_detail_back),
                contentDescription = stringResource(R.string.showcase_detail_back_description),
                focusRequester = requesterFor(ShowcaseDetailFocus.BACK),
                onFocused = { focused(ShowcaseDetailFocus.BACK) },
                onClick = onBack,
            )
        }
    }
}
