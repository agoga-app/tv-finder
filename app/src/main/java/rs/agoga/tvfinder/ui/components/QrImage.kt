package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.DesignTokens
import rs.agoga.tvfinder.util.qr.QrCode
import kotlin.math.floor

/**
 * QR matrica u Canvas-u (0.8-pilot): crni moduli na belom, tiha zona od 4 modula, svaki modul ceo broj piksela
 * (oštre ivice, kamera telefona čita lakše). Nije fokusabilan.
 */
@Composable
fun QrImage(code: QrCode, contentDescription: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.semantics { this.contentDescription = contentDescription }) {
        val quiet = DesignTokens.PhoneQr.QUIET_ZONE_MODULES
        val modules = code.size + 2 * quiet
        val cell = floor(size.minDimension / modules).coerceAtLeast(1f)
        val total = cell * modules
        val left = floor((size.width - total) / 2)
        val top = floor((size.height - total) / 2)
        drawRect(color = AppColors.qrLight, topLeft = Offset(left, top), size = Size(total, total))
        val module = Size(cell, cell)
        for (y in 0 until code.size) {
            for (x in 0 until code.size) {
                if (code[x, y]) {
                    drawRect(color = AppColors.qrDark, topLeft = Offset(left + (x + quiet) * cell, top + (y + quiet) * cell), size = module)
                }
            }
        }
    }
}
