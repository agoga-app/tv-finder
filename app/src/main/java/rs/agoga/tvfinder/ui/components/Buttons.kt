package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

/**
 * `button-primary` v2 (DESIGN.md, #239): 60 dp, potpuno zaobljeno, najmanje 200 dp, `title`. Van fokusa staklo,
 * u fokusu zlatna površina, tamni tekst i sjaj. [play]: ▶ ispred teksta (Watch); [logo]: mali logo usluge desno.
 */
@Composable
fun PrimaryButton(
    text: String,
    contentDescription: String,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    play: Boolean = false,
    logo: Painter? = null,
) {
    FocusSurface(
        contentDescription = contentDescription,
        focusRequester = focusRequester,
        onFocused = onFocused,
        onClick = onClick,
        cornerRadius = AppDimens.buttonPrimaryHeight / 2,
        background = { focused -> if (focused) AppColors.accent else AppColors.glass },
        edge = AppColors.glassEdge,
        modifier = modifier
            .height(AppDimens.buttonPrimaryHeight)
            .defaultMinSize(minWidth = AppDimens.buttonPrimaryMinWidth),
        contentAlignment = Alignment.CenterStart,
    ) { focused ->
        val ink = if (focused) AppColors.onAccent else AppColors.inkPrimary
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppDimens.s4),
            modifier = Modifier.padding(start = AppDimens.s5, end = if (logo != null) AppDimens.s3 else AppDimens.s5),
        ) {
            if (play) AppIcon(IconKind.PLAY, ink, size = AppDimens.playIcon)
            Text(text = text, style = AppType.title, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (logo != null) {
                Spacer(Modifier.width(AppDimens.s2))
                Image(
                    painter = logo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(AppDimens.heroButtonLogo).clip(RoundedCornerShape(AppDimens.roundedSm)),
                )
            }
        }
    }
}

/**
 * `button-secondary` v2: staklo 56 dp, potpuno zaobljeno, `label`; u fokusu zlatna površina i tamni tekst.
 * [icon] ispred teksta; bez [text] (null) dugme je okruglo i nosi samo ikonicu (zupčanik u zaglavlju E1).
 */
@Composable
fun SecondaryButton(
    text: String?,
    contentDescription: String,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: IconKind? = null,
) {
    val round = text == null
    FocusSurface(
        contentDescription = contentDescription,
        focusRequester = focusRequester,
        onFocused = onFocused,
        onClick = onClick,
        cornerRadius = AppDimens.buttonSecondaryHeight / 2,
        background = { focused -> if (focused) AppColors.accent else AppColors.glass },
        edge = AppColors.glassEdge,
        modifier = if (round) modifier.size(AppDimens.buttonSecondaryHeight) else modifier.height(AppDimens.buttonSecondaryHeight),
    ) { focused ->
        val ink = if (focused) AppColors.onAccent else AppColors.inkSecondary
        if (round) {
            icon?.let { AppIcon(it, ink) }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppDimens.s3),
                modifier = Modifier.padding(horizontal = AppDimens.s5),
            ) {
                icon?.let { AppIcon(it, ink) }
                Text(text = text.orEmpty(), style = AppType.label, color = if (focused) AppColors.onAccent else AppColors.inkPrimary, maxLines = 1)
            }
        }
    }
}
