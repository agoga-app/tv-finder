package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import rs.agoga.tvfinder.domain.usecase.CardLogo
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType
import rs.agoga.tvfinder.ui.theme.DesignTokens

/**
 * `poster-card` iz DESIGN.md: plakat 2:3 širok 130 dp, ispod naziv (`label`, 2 reda) i red
 * „2024 · Series“ u `ink-secondary`. Bez plakata ([poster] == null): površina `surface-raised` i naziv
 * u sredini (`title`). Fokus je na plakatu; u fokusu naziv prelazi u `ink-primary`.
 * Prototip #200: [logos] (najviše 3) su značke usluga u donjem levom uglu plakata, na tamnoj podlozi da se
 * čitaju na svakom plakatu; instalirana usluga ima žuti okvir. [whereLine] je red „Netflix“ / „Max · Disney+“
 * ispod godine; null = još se učitava (prigušeno „…“).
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
    logos: List<CardLogo> = emptyList(),
    whereLine: String? = null,
    whereLoadingText: String = "",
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
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                if (logos.isNotEmpty()) LogoBadges(logos, Modifier.align(Alignment.BottomStart).padding(AppDimens.s1))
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
        Text(
            text = whereLine ?: whereLoadingText,
            style = AppType.caption,
            color = if (whereLine == null) AppColors.inkMuted else AppColors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LogoBadges(logos: List<CardLogo>, modifier: Modifier) {
    val shape = RoundedCornerShape(AppDimens.roundedSm)
    Row(
        horizontalArrangement = Arrangement.spacedBy(AppDimens.s1),
        modifier = modifier.background(AppColors.scrim, shape).padding(AppDimens.s1),
    ) {
        logos.take(3).forEach { logo ->
            val painter = logoPainter(logo.logoPath)
            val ring = if (logo.installed) AppColors.accent else AppColors.transparent
            Box(
                modifier = Modifier.size(AppDimens.posterLogo).clip(shape).background(AppColors.surfaceRaised, shape).border(AppDimens.focusRingWidth / 2, ring, shape),
                contentAlignment = Alignment.Center,
            ) {
                if (painter != null) {
                    Image(painter = painter, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(shape))
                } else {
                    Text(text = logo.name.take(1), style = AppType.caption, color = AppColors.inkPrimary)
                }
            }
        }
    }
}
