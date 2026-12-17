package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import rs.agoga.tvfinder.ui.theme.AppDimens

/**
 * Ikonice v2 (#239) nacrtane u kodu: bez fajlova, fontova ikonica i biblioteka. Nisu fokusabilne;
 * opis za čitač ekrana nosi element u kome stoje.
 */
enum class IconKind { SEARCH, PHONE, GEAR, PLAY }

@Composable
fun AppIcon(kind: IconKind, color: Color, modifier: Modifier = Modifier, size: Dp = AppDimens.icon) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.1f
        when (kind) {
            IconKind.SEARCH -> {
                val r = w * 0.3f
                val c = Offset(w * 0.42f, w * 0.42f)
                drawCircle(color, radius = r, center = c, style = Stroke(stroke))
                drawLine(color, Offset(c.x + r * 0.72f, c.y + r * 0.72f), Offset(w * 0.9f, w * 0.9f), strokeWidth = stroke * 1.3f, cap = StrokeCap.Round)
            }
            IconKind.PHONE -> {
                val pw = w * 0.5f
                val left = (w - pw) / 2
                drawRoundRect(color, topLeft = Offset(left, w * 0.06f), size = Size(pw, w * 0.88f), cornerRadius = CornerRadius(w * 0.1f), style = Stroke(stroke))
                drawLine(color, Offset(w * 0.44f, w * 0.8f), Offset(w * 0.56f, w * 0.8f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            IconKind.GEAR -> {
                val c = Offset(w / 2, w / 2)
                for (i in 0 until 8) {
                    rotate(degrees = i * 45f, pivot = c) {
                        drawRoundRect(color, topLeft = Offset(w * 0.42f, w * 0.04f), size = Size(w * 0.16f, w * 0.22f), cornerRadius = CornerRadius(w * 0.03f))
                    }
                }
                drawCircle(color, radius = w * 0.25f, center = c, style = Stroke(w * 0.16f))
            }
            IconKind.PLAY -> {
                val path = Path().apply {
                    moveTo(w * 0.18f, w * 0.08f)
                    lineTo(w * 0.92f, w * 0.5f)
                    lineTo(w * 0.18f, w * 0.92f)
                    close()
                }
                drawPath(path, color)
            }
        }
    }
}

/** Tačka stanja (● Saved / ● Missing) ili „instalirano“ na znački. */
@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = AppDimens.statusDot) {
    Canvas(modifier = modifier.size(size)) { drawCircle(color) }
}
