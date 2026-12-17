package rs.agoga.tvfinder.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppMotion
import rs.agoga.tvfinder.ui.theme.DesignTokens

/**
 * false dok traje splash iz 0.1b: tada nijedan element ne može da dobije fokus (Recenzent, 0.1b),
 * pa ni Compose ne fokusira prvi element sam. AppRoot ga postavlja iz stanja splasha u MainActivity.
 */
val LocalFocusEnabled = compositionLocalOf { true }

/** Slojevi zlatnog sjaja (DESIGN.md Elevation v2): crtani prstenovi, isti na svakom TV-u (bez sistemske senke). */
private const val GLOW_LAYERS = 6

/**
 * Jedini fokusabilni element u ui/ (UX-DR2, UX-DR14). Fokus v2 (#239): zlatni okvir 2,5 dp, uvećanje 1,08,
 * podizanje 3 dp i zlatni sjaj, 200 ms FastOutSlowIn; uvek okvir i uvećanje zajedno. [contentDescription] je
 * obavezan (nije nullable). [background] daje boju površine po stanju fokusa; [edge] tanku ivicu stakla van fokusa.
 * [dimWhenIdle]: kartica van fokusa na 82 % svetline. Animacija se čita samo u fazi crtanja (graphicsLayer i
 * drawWithContent), pa promena fokusa ne rekomponuje okolni red ni mrežu; [content] dobija da li je u fokusu.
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
    edge: Color = AppColors.transparent,
    dimWhenIdle: Boolean = false,
    content: @Composable (focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focusEnabled = LocalFocusEnabled.current
    val progress = animateFloatAsState(if (focused) 1f else 0f, AppMotion.focus(), label = "focus")
    val idleFill = background(false)
    val focusFill = background(true)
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
                val p = progress.value
                val scale = 1f + (DesignTokens.FocusRing.SCALE - 1f) * p
                scaleX = scale
                scaleY = scale
                translationY = -AppDimens.focusLift.toPx() * p
            }
            .drawWithContent {
                val p = progress.value
                val radius = cornerRadius.toPx().coerceAtMost(size.minDimension / 2)
                if (p > 0f) drawGlow(p, radius)
                drawRoundRect(color = lerp(idleFill, focusFill, p), cornerRadius = CornerRadius(radius))
                drawContent()
                if (dimWhenIdle && p < 1f) drawRoundRect(AppColors.unfocusedDim.copy(alpha = AppColors.unfocusedDim.alpha * (1f - p)), cornerRadius = CornerRadius(radius))
                val ring = AppDimens.focusRingWidth.toPx()
                val ringColor = if (p > 0f) AppColors.accent.copy(alpha = p) else edge
                if (ringColor.alpha > 0f) {
                    drawRoundRect(
                        color = ringColor,
                        topLeft = Offset(ring / 2, ring / 2),
                        size = Size(size.width - ring, size.height - ring),
                        cornerRadius = CornerRadius((radius - ring / 2).coerceAtLeast(0f)),
                        style = Stroke(width = if (p > 0f) ring else AppDimens.hairline.toPx()),
                    )
                }
            }
            .semantics { this.contentDescription = contentDescription }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = contentAlignment,
    ) {
        content(focused)
    }
}

/** Zlatni sjaj: prstenovi koji se šire do [AppDimens.focusGlow] i blede (kvadratno), samo dok fokus postoji. */
private fun DrawScope.drawGlow(progress: Float, radius: Float) {
    val glow = AppDimens.focusGlow.toPx()
    val base = AppColors.accentGlow
    for (i in GLOW_LAYERS downTo 1) {
        val t = i / GLOW_LAYERS.toFloat()
        val spread = glow * t
        val fade = ((1f - t) * (1f - t) + 0.08f) * 0.5f
        drawRoundRect(
            color = base.copy(alpha = base.alpha * fade * progress),
            topLeft = Offset(-spread, -spread),
            size = Size(size.width + 2 * spread, size.height + 2 * spread),
            cornerRadius = CornerRadius(radius + spread),
        )
    }
}
