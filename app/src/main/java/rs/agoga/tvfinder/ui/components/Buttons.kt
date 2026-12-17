package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.tv.material3.Text
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

/** `button-primary` iz DESIGN.md: 56 dp, najmanje 200 dp, `title`; u fokusu žuta površina i tamni tekst. */
@Composable
fun PrimaryButton(
    text: String,
    contentDescription: String,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        contentDescription = contentDescription,
        focusRequester = focusRequester,
        onFocused = onFocused,
        onClick = onClick,
        cornerRadius = AppDimens.roundedMd,
        background = { focused -> if (focused) AppColors.accent else AppColors.surfaceRaised },
        modifier = modifier
            .height(AppDimens.buttonPrimaryHeight)
            .defaultMinSize(minWidth = AppDimens.buttonPrimaryMinWidth),
        contentAlignment = Alignment.CenterStart,
    ) { focused ->
        Text(
            text = text,
            style = AppType.title,
            color = if (focused) AppColors.onAccent else AppColors.inkPrimary,
            modifier = Modifier.padding(horizontal = AppDimens.s5),
        )
    }
}

/** `button-secondary` iz DESIGN.md: 48 dp, `label`, providna; u fokusu {colors.surface-focus}. */
@Composable
fun SecondaryButton(
    text: String,
    contentDescription: String,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        contentDescription = contentDescription,
        focusRequester = focusRequester,
        onFocused = onFocused,
        onClick = onClick,
        cornerRadius = AppDimens.roundedMd,
        background = { focused -> if (focused) AppColors.surfaceFocus else AppColors.transparent },
        modifier = modifier.height(AppDimens.buttonSecondaryHeight),
    ) { focused ->
        Text(
            text = text,
            style = AppType.label,
            color = if (focused) AppColors.inkPrimary else AppColors.inkSecondary,
            modifier = Modifier.padding(horizontal = AppDimens.s5),
        )
    }
}
