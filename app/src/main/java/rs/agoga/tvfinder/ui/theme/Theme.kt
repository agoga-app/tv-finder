package rs.agoga.tvfinder.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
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
 * Priča 0.3, premium v2 (#239/#240): tema iz DESIGN.md za Compose for TV (UX-DR1). Jedino mesto gde tokeni postaju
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
    val glass = Color(DesignTokens.Colors.GLASS)
    val glassEdge = Color(DesignTokens.Colors.GLASS_EDGE)
    val accentGlow = Color(DesignTokens.Colors.ACCENT_GLOW)
    val logoTile = Color(DesignTokens.Colors.LOGO_TILE)
    val transparent = Color.Transparent

    /** Gradijenti preko slike naslova i dna plakata (DESIGN.md Imagery): pozadina koja bledi do providne. */
    val bgClear = bg.copy(alpha = 0f)
    val bgTopBand = bg.copy(alpha = 0.85f)
    val posterScrimClear = logoTile.copy(alpha = 0f)
    val posterScrim = logoTile.copy(alpha = DesignTokens.PosterCard.LOGO_SCRIM)

    /** Kartica van fokusa na 82 % svetline: crni sloj 18 %. */
    val unfocusedDim = logoTile.copy(alpha = 1f - DesignTokens.FocusRing.UNFOCUSED_BRIGHTNESS)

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
    letterSpacing = letterSpacingEm.em,
)

/** Uloge iz DESIGN.md. Ekrani koriste samo ove stilove. */
object AppType {
    val hero = DesignTokens.Type.HERO.style()
    val display = DesignTokens.Type.DISPLAY.style()
    val headline = DesignTokens.Type.HEADLINE.style()
    val title = DesignTokens.Type.TITLE.style()
    val body = DesignTokens.Type.BODY.style()
    val label = DesignTokens.Type.LABEL.style()
    val chip = DesignTokens.Type.CHIP.style()
    val caption = DesignTokens.Type.CAPTION.style()
}

/**
 * Svih 15 mesta Material tipografije je popunjeno ulogama iz DESIGN.md, pa ni podrazumevani stil
 * (npr. labelSmall 11 sp iz tv-material) ne može da prikaže tekst ispod 14 sp.
 */
val AppTypography = Typography(
    displayLarge = AppType.hero,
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
    labelMedium = AppType.chip,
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
    val s1: Dp = DesignTokens.Spacing.S1.dp
    val s2: Dp = DesignTokens.Spacing.S2.dp
    val s3: Dp = DesignTokens.Spacing.S3.dp
    val s4: Dp = DesignTokens.Spacing.S4.dp
    val s5: Dp = DesignTokens.Spacing.S5.dp
    val s6: Dp = DesignTokens.Spacing.S6.dp
    val s7: Dp = DesignTokens.Spacing.S7.dp
    val s8: Dp = DesignTokens.Spacing.S8.dp
    val cardGap: Dp = DesignTokens.Spacing.CARD_GAP.dp
    val zero: Dp = 0.dp
    val hairline: Dp = 1.dp
    val roundedSm: Dp = DesignTokens.Rounded.SM.dp
    val roundedMd: Dp = DesignTokens.Rounded.MD.dp
    val roundedLg: Dp = DesignTokens.Rounded.LG.dp
    val roundedXl: Dp = DesignTokens.Rounded.XL.dp
    val focusRingWidth: Dp = DesignTokens.FocusRing.WIDTH_DP.dp
    val focusLift: Dp = DesignTokens.FocusRing.LIFT_DP.dp
    val focusGlow: Dp = DesignTokens.FocusRing.GLOW_DP.dp
    val buttonPrimaryHeight: Dp = DesignTokens.ButtonPrimary.HEIGHT_DP.dp
    val buttonPrimaryMinWidth: Dp = DesignTokens.ButtonPrimary.MIN_WIDTH_DP.dp
    val buttonSecondaryHeight: Dp = DesignTokens.ButtonSecondary.HEIGHT_DP.dp
    val posterWidth: Dp = DesignTokens.PosterCard.WIDTH_DP.dp
    val posterLogo: Dp = DesignTokens.PosterCard.LOGO_DP.dp
    val installedDot: Dp = DesignTokens.PosterCard.INSTALLED_DOT_DP.dp
    val queryBarHeight: Dp = DesignTokens.QueryBar.HEIGHT_DP.dp
    val textFieldWidth: Dp = DesignTokens.QueryBar.FIELD_WIDTH_DP.dp
    val panelBadge: Dp = DesignTokens.TitlePanel.BADGE_DP.dp
    val heroOverviewWidth: Dp = DesignTokens.Hero.OVERVIEW_WIDTH_DP.dp
    val heroColumnWidth: Dp = DesignTokens.Hero.COLUMN_WIDTH_DP.dp
    val heroFallbackPoster: Dp = DesignTokens.Hero.FALLBACK_POSTER_DP.dp
    val heroButtonLogo: Dp = DesignTokens.Hero.BUTTON_LOGO_DP.dp
    val heroButtonWidth: Dp = DesignTokens.Hero.BUTTON_WIDTH_DP.dp
    val searchTopBand: Dp = DesignTokens.SearchBackdrop.TOP_BAND_DP.dp
    val chipHeight: Dp = DesignTokens.Chip.HEIGHT_DP.dp
    val settingsRowHeight: Dp = DesignTokens.SettingsRow.HEIGHT_DP.dp
    val settingsCardWidth: Dp = DesignTokens.SettingsRow.CARD_WIDTH_DP.dp
    val settingsLogoHeight: Dp = DesignTokens.SettingsRow.LOGO_HEIGHT_DP.dp
    val statusDot: Dp = DesignTokens.SettingsRow.STATUS_DOT_DP.dp
    val qrCard: Dp = DesignTokens.PhoneQr.CARD_DP.dp
    val qrSize: Dp = DesignTokens.PhoneQr.SIZE_DP.dp
    val countdownBar: Dp = DesignTokens.PhoneQr.COUNTDOWN_BAR_DP.dp
    val icon: Dp = DesignTokens.Icon.SIZE_DP.dp
    val playIcon: Dp = DesignTokens.Icon.PLAY_DP.dp
    val screenOffset: Dp = DesignTokens.Motion.SCREEN_OFFSET_DP.dp
}

/** Pokret iz DESIGN.md `motion`. */
object AppMotion {
    fun <T> focus(): TweenSpec<T> = tween(DesignTokens.Motion.FOCUS_MS, easing = FastOutSlowInEasing)
    fun <T> panel(): TweenSpec<T> = tween(DesignTokens.Motion.PANEL_FADE_MS, easing = FastOutSlowInEasing)
    fun <T> backdrop(): TweenSpec<T> = tween(DesignTokens.Motion.BACKDROP_FADE_MS, easing = FastOutSlowInEasing)
    fun <T> screen(): TweenSpec<T> = tween(DesignTokens.Motion.SCREEN_FADE_MS, easing = FastOutSlowInEasing)
    val SETTLE_MS: Long = DesignTokens.Motion.SETTLE_MS.toLong()
    const val POSTER_FADE_MS = DesignTokens.Motion.POSTER_FADE_MS
}

@Composable
fun TvFinderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColorScheme, typography = AppTypography, content = content)
}
