package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.tv.material3.Text
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

/** `chip` v2 (DESIGN.md): staklo 32 dp, potpuno zaobljen, tekst `chip`. Nije fokusabilan (godina, tip). */
@Composable
fun Chip(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(AppDimens.chipHeight / 2)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(AppDimens.chipHeight)
            .background(AppColors.glass, shape)
            .border(AppDimens.hairline, AppColors.glassEdge, shape)
            .padding(horizontal = AppDimens.s4),
    ) {
        Text(text = text, style = AppType.chip, color = AppColors.inkPrimary, maxLines = 1)
    }
}
