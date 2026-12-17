package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Text
import rs.agoga.tvfinder.domain.usecase.CardLogo
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType
import rs.agoga.tvfinder.ui.theme.DesignTokens

/**
 * `poster-card` v2 (DESIGN.md, #239, odluka 2): plakat 2:3 širok 136 dp, zaobljenje 10 dp, **bez teksta ispod**
 * (naziv, godina i usluge su u panelu iznad reda). Na dnu plakata gradijent (crna 0 → 92 %) i do 3 značke usluga
 * od 32 dp: instalirana ima zlatnu tačku, neinstalirana je na 62 %. Bez plakata ([poster] == null): površina
 * `surface-raised` i naziv u sredini (`title`). Van fokusa kartica je na 82 % svetline.
 */
@Composable
fun PosterCard(
    title: String,
    poster: Painter?,
    contentDescription: String,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    logos: List<CardLogo> = emptyList(),
) {
    val shape = RoundedCornerShape(AppDimens.roundedMd)
    FocusSurface(
        contentDescription = contentDescription,
        focusRequester = focusRequester,
        onFocused = onFocused,
        onClick = onClick,
        cornerRadius = AppDimens.roundedMd,
        background = { AppColors.surfaceRaised },
        dimWhenIdle = true,
        modifier = modifier.width(AppDimens.posterWidth).aspectRatio(DesignTokens.PosterCard.ASPECT),
    ) {
        Box(modifier = Modifier.fillMaxSize().clip(shape), contentAlignment = Alignment.Center) {
            if (poster != null) {
                Image(painter = poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text(text = title, style = AppType.title, color = AppColors.inkPrimary, textAlign = TextAlign.Center, modifier = Modifier.padding(AppDimens.s3))
            }
            if (logos.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(AppColors.posterScrimClear, AppColors.posterScrim))),
                ) {
                    ServiceBadges(
                        logos = logos,
                        size = AppDimens.posterLogo,
                        modifier = Modifier.padding(start = AppDimens.s2, end = AppDimens.s2, top = AppDimens.s6, bottom = AppDimens.s2),
                    )
                }
            }
        }
    }
}

/** Značke usluga (v2): logo TMDB w92, instalirana = zlatna tačka u gornjem desnom uglu, neinstalirana na 62 %. */
@Composable
fun ServiceBadges(logos: List<CardLogo>, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(AppDimens.roundedSm)
    Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s2), modifier = modifier) {
        logos.take(3).forEach { logo ->
            Box(modifier = Modifier.size(size)) {
                val painter = logoPainter(logo.logoPath)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (logo.installed) 1f else DesignTokens.PosterCard.NOT_INSTALLED_ALPHA)
                        .clip(shape)
                        .background(AppColors.surfaceRaised, shape),
                ) {
                    if (painter != null) {
                        Image(painter = painter, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text(text = logo.name.take(1), style = AppType.caption, color = AppColors.inkPrimary)
                    }
                }
                if (logo.installed) {
                    StatusDot(
                        color = AppColors.accent,
                        size = AppDimens.installedDot,
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = AppDimens.installedDot / 2, y = -AppDimens.installedDot / 2),
                    )
                }
            }
        }
    }
}
