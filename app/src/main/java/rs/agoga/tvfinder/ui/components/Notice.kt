package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.tv.material3.Text
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

/** `banner` iz DESIGN.md: jedna rečenica obaveštenja iznad rezultata, nefokusabilna. */
@Composable
fun NoticeBanner(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(AppColors.surfaceRaised, RoundedCornerShape(AppDimens.roundedMd))
            .padding(horizontal = AppDimens.s4, vertical = AppDimens.s3),
    ) {
        Text(text = text, style = AppType.body, color = AppColors.warn)
    }
}
