package rs.agoga.tvfinder.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.DesignTokens

/**
 * false dok traje splash iz 0.1b: tada nijedan element ne može da dobije fokus (Recenzent, 0.1b),
 * pa ni Compose ne fokusira prvi element sam. AppRoot ga postavlja iz stanja splasha u MainActivity.
 */
val LocalFocusEnabled = compositionLocalOf { true }

/**
 * Jedini fokusabilni element u ui/ (UX-DR2, UX-DR14). Fokus: žuti okvir 3 dp, uvećanje 1,06,
 * prelaz 150 ms, uvek okvir i uvećanje zajedno. [contentDescription] je obavezan (nije nullable).
 * [background] daje boju površine za stanje fokusa; [content] dobija da li je element u fokusu.
 */
@Composable
fun FocusSurface(
    contentDescription: String,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    cornerRadius: Dp,
    background: (focused: Boolean) -> Color,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    onFocusChange: (Boolean) -> Unit = {},
    content: @Composable (focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focusEnabled = LocalFocusEnabled.current
    val duration = DesignTokens.FocusRing.DURATION_MS
    val scale by animateFloatAsState(if (focused) DesignTokens.FocusRing.SCALE else 1f, tween(duration), label = "focusScale")
    val ring by animateColorAsState(if (focused) AppColors.accent else AppColors.transparent, tween(duration), label = "focusRing")
    val fill by animateColorAsState(background(focused), tween(duration), label = "focusFill")
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .focusRequester(focusRequester)
            .focusProperties { canFocus = focusEnabled }
            .onFocusChanged {
                focused = it.isFocused
                onFocusChange(it.isFocused)
                if (it.isFocused) onFocused()
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(fill, shape)
            .border(AppDimens.focusRingWidth, ring, shape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = contentAlignment,
    ) {
        content(focused)
    }
}
