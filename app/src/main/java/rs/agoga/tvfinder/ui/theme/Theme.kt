package rs.agoga.tvfinder.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ColorScheme
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

/**
 * Priča 0.3: tema iz DESIGN.md za Compose for TV (UX-DR1). Jedino mesto gde tokeni postaju
 * Color, TextStyle i Dp. Zamenjuje privremenu tamnu šemu iz 0.1 (Murat #149 N1: pozadina {colors.bg}).
 */
object AppColors {
    val bg = Color(DesignTokens.Colors.BG)
    val surface = Color(DesignTokens.Colors.SURFACE)
    val surfaceRaised = Color(DesignTokens.Colors.SURFACE_RAISED)
    val surfaceFocus = Color(DesignTokens.Colors.SURFACE_FOCUS)
    val inkPrimary = Color(DesignTokens.Colors.INK_PRIMARY)
    val inkSecondary = Color(DesignTokens.Colors.INK_SECONDARY)
    val inkMuted = Color(DesignTokens.Colors.INK_MUTED)
    val accent = Color(DesignTokens.Colors.ACCENT)
    val onAccent = Color(DesignTokens.Colors.ON_ACCENT)
    val ok = Color(DesignTokens.Colors.OK)
    val warn = Color(DesignTokens.Colors.WARN)
    val error = Color(DesignTokens.Colors.ERROR)
    val scrim = Color(DesignTokens.Colors.SCRIM)
    val transparent = Color.Transparent

    /** QR: crni moduli na belom, bez obzira na tamnu temu (kamere telefona to najlakše čitaju). */
    val qrDark = Color.Black
    val qrLight = Color.White
    val showcasePosterTop = Color(DesignTokens.ShowcasePoster.TOP)
    val showcasePosterBottom = Color(DesignTokens.ShowcasePoster.BOTTOM)
}

private fun DesignTokens.TypeRole.style(): TextStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontSize = sizeSp.sp,
    fontWeight = FontWeight(weight),
    lineHeight = lineHeight.em,
)

/** Uloge iz DESIGN.md. Ekrani koriste samo ove stilove. */
object AppType {
    val display = DesignTokens.Type.DISPLAY.style()
    val headline = DesignTokens.Type.HEADLINE.style()
    val title = DesignTokens.Type.TITLE.style()
    val body = DesignTokens.Type.BODY.style()
    val label = DesignTokens.Type.LABEL.style()
    val caption = DesignTokens.Type.CAPTION.style()
}

/**
 * Svih 15 mesta Material tipografije je popunjeno ulogama iz DESIGN.md, pa ni podrazumevani stil
 * (npr. labelSmall 11 sp iz tv-material) ne može da prikaže tekst ispod 14 sp.
 */
val AppTypography = Typography(
    displayLarge = AppType.display,
    displayMedium = AppType.display,
    displaySmall = AppType.display,
    headlineLarge = AppType.headline,
    headlineMedium = AppType.headline,
    headlineSmall = AppType.headline,
    titleLarge = AppType.title,
    titleMedium = AppType.title,
    titleSmall = AppType.title,
    bodyLarge = AppType.body,
    bodyMedium = AppType.body,
    bodySmall = AppType.body,
    labelLarge = AppType.label,
    labelMedium = AppType.label,
    labelSmall = AppType.caption,
)

/** Tamna šema: pozadina {colors.bg}, tekst {colors.ink-primary}; nema belog bleska posle splasha. */
val AppColorScheme: ColorScheme = darkColorScheme(
    background = AppColors.bg,
    surface = AppColors.bg,
    onBackground = AppColors.inkPrimary,
    onSurface = AppColors.inkPrimary,
    surfaceVariant = AppColors.surfaceRaised,
    onSurfaceVariant = AppColors.inkSecondary,
    primary = AppColors.accent,
    onPrimary = AppColors.onAccent,
)

object AppDimens {
    val safeX: Dp = DesignTokens.Spacing.SAFE_X.dp
    val safeY: Dp = DesignTokens.Spacing.SAFE_Y.dp
    val s2: Dp = DesignTokens.Spacing.S2.dp
    val s3: Dp = DesignTokens.Spacing.S3.dp
    val s4: Dp = DesignTokens.Spacing.S4.dp
    val s5: Dp = DesignTokens.Spacing.S5.dp
    val s6: Dp = DesignTokens.Spacing.S6.dp
    val roundedSm: Dp = DesignTokens.Rounded.SM.dp
    val roundedMd: Dp = DesignTokens.Rounded.MD.dp
    val focusRingWidth: Dp = DesignTokens.FocusRing.WIDTH_DP.dp
    val buttonPrimaryHeight: Dp = DesignTokens.ButtonPrimary.HEIGHT_DP.dp
    val buttonPrimaryMinWidth: Dp = DesignTokens.ButtonPrimary.MIN_WIDTH_DP.dp
    val buttonSecondaryHeight: Dp = DesignTokens.ButtonSecondary.HEIGHT_DP.dp
    val posterWidth: Dp = DesignTokens.PosterCard.WIDTH_DP.dp
    val posterLogo: Dp = DesignTokens.PosterCard.LOGO_DP.dp
    val queryBarHeight: Dp = DesignTokens.QueryBar.HEIGHT_DP.dp
    val s1: Dp = DesignTokens.Spacing.S1.dp
    val detailPosterWidth: Dp = (DesignTokens.PosterCard.WIDTH_DP * 2).dp
    val textFieldWidth: Dp = DesignTokens.QueryBar.FIELD_WIDTH_DP.dp
    val qrSize: Dp = DesignTokens.PhoneQr.SIZE_DP.dp
}

@Composable
fun TvFinderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColorScheme, typography = AppTypography, content = content)
}
