package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.DesignTokens
import rs.agoga.tvfinder.util.qr.QrCode
import kotlin.math.floor

/**
 * QR za ekran (N7, pregled 5.1): nepromenljiv omot, pa Compose preskače [QrImage] kad se ekran rekomponuje
 * zbog odbrojavanja svake sekunde. Pravi se jednom po adresi (remember u PhoneInputOverlay).
 */
@Immutable
class QrPicture(val code: QrCode)

/**
 * QR matrica (0.8-pilot): crni moduli na belom, tiha zona od 4 modula, svaki modul ceo broj piksela
 * (oštre ivice, kamera telefona čita lakše). Nije fokusabilan. N7: moduli su jedna putanja napravljena jednom po
 * veličini (drawWithCache), ne ~500 pravougaonika pri svakom crtanju.
 */
@Composable
fun QrImage(picture: QrPicture, contentDescription: String, modifier: Modifier = Modifier) {
    val code = picture.code
    Spacer(
        modifier = modifier
            .semantics { this.contentDescription = contentDescription }
            .drawWithCache {
                val quiet = DesignTokens.PhoneQr.QUIET_ZONE_MODULES
                val modules = code.size + 2 * quiet
                val cell = floor(size.minDimension / modules).coerceAtLeast(1f)
                val total = cell * modules
                val left = floor((size.width - total) / 2)
                val top = floor((size.height - total) / 2)
                val dark = Path()
                for (y in 0 until code.size) {
                    for (x in 0 until code.size) {
                        if (code[x, y]) {
                            val l = left + (x + quiet) * cell
                            val t = top + (y + quiet) * cell
                            dark.addRect(androidx.compose.ui.geometry.Rect(l, t, l + cell, t + cell))
                        }
                    }
                }
                onDrawBehind {
                    drawRect(color = AppColors.qrLight, topLeft = Offset(left, top), size = Size(total, total))
                    drawPath(dark, color = AppColors.qrDark)
                }
            },
    )
}
