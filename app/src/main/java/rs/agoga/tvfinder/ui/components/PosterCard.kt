package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType
import rs.agoga.tvfinder.ui.theme.DesignTokens

/**
 * `poster-card` iz DESIGN.md: plakat 2:3 širok 130 dp, ispod naziv (`label`, 2 reda) i red
 * „2024 · Series“ u `ink-secondary`. Bez plakata ([poster] == null): površina `surface-raised` i naziv
 * u sredini (`title`). Fokus je na plakatu; u fokusu naziv prelazi u `ink-primary`.
 */
@Composable
fun PosterCard(
    title: String,
    yearAndType: String,
    poster: Painter?,
    contentDescription: String,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier.width(AppDimens.posterWidth)) {
        FocusSurface(
            contentDescription = contentDescription,
            focusRequester = focusRequester,
            onFocused = onFocused,
            onClick = onClick,
            cornerRadius = AppDimens.roundedSm,
            background = { AppColors.surfaceRaised },
            modifier = Modifier.aspectRatio(DesignTokens.PosterCard.ASPECT),
            onFocusChange = { focused = it },
        ) {
            if (poster != null) {
                Image(
                    painter = poster,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(AppDimens.roundedSm)),
                )
            } else {
                Text(
                    text = title,
                    style = AppType.title,
                    color = AppColors.inkPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(AppDimens.s3),
                )
            }
        }
        Text(
            text = title,
            style = AppType.label,
            color = if (focused) AppColors.inkPrimary else AppColors.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = AppDimens.s2),
        )
        Text(text = yearAndType, style = AppType.label, color = AppColors.inkSecondary, maxLines = 1)
    }
}
