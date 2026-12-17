package rs.agoga.tvfinder.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.ui.theme.DesignTokens

/**
 * Priča 0.3 (UX-DR1, UX-DR2): tokeni u kodu su isti kao u docs/02-ux/DESIGN.md (Sally), i nijedan tekst
 * nije ispod 14 sp. Test čita sam DESIGN.md, pa promena u dokumentu bez promene koda obara test.
 */
class DesignTokensTest {

    private val front: String by lazy {
        File("../docs/02-ux/DESIGN.md").readText().replace("\r\n", "\n").substringAfter("---\n").substringBefore("\n---")
    }

    /** Linije jednog bloka prvog nivoa iz YAML zaglavlja (npr. `colors:`), bez spoljne biblioteke. */
    private fun section(name: String): List<String> =
        front.substringAfter("\n$name:\n").lines().takeWhile { it.startsWith("  ") || it.isBlank() }

    private fun yamlColor(hex: String): Long {
        val h = hex.removePrefix("#")
        return when (h.length) {
            6 -> 0xFF000000L or h.toLong(16)
            8 -> (h.substring(6).toLong(16) shl 24) or h.substring(0, 6).toLong(16)
            else -> error("neočekivana boja $hex")
        }
    }

    @Test
    fun story03_colorsMatchDesignMd() {
        val doc = section("colors").mapNotNull { Regex("""^  ([\w-]+): '(#[0-9A-Fa-f]+)'""").find(it) }
            .associate { it.groupValues[1] to yamlColor(it.groupValues[2]) }
        assertEquals("iste boje i ista imena", doc.keys, DesignTokens.Colors.byName.keys)
        for ((name, argb) in doc) {
            assertEquals("boja $name", argb, DesignTokens.Colors.byName.getValue(name))
        }
    }

    @Test
    fun story03_typographyMatchesDesignMd() {
        val lines = section("typography")
        val doc = mutableMapOf<String, List<Float>>()
        var role: String? = null
        var size = 0
        var weight = 0
        var lineHeight = 0f
        for (line in lines) {
            Regex("""^  (\w+):$""").find(line)?.let { role = it.groupValues[1] }
            Regex("""fontSize: (\d+)sp""").find(line)?.let { size = it.groupValues[1].toInt() }
            Regex("""fontWeight: (\d+)""").find(line)?.let { weight = it.groupValues[1].toInt() }
            Regex("""lineHeight: ([\d.]+)""").find(line)?.let { lineHeight = it.groupValues[1].toFloat() }
            // v2 (#240): svaka uloga ima i letterSpacing u em; red letterSpacing zatvara ulogu.
            Regex("""letterSpacing: (-?[\d.]+)em""").find(line)?.let {
                doc[role!!] = listOf(size.toFloat(), weight.toFloat(), lineHeight, it.groupValues[1].toFloat())
            }
        }
        assertEquals(DesignTokens.Type.all.map { it.name }.toSet(), doc.keys)
        for (r in DesignTokens.Type.all) {
            assertEquals("uloga ${r.name}", doc.getValue(r.name), listOf(r.sizeSp.toFloat(), r.weight.toFloat(), r.lineHeight, r.letterSpacingEm))
        }
    }

    @Test
    fun story03_noTextBelow14sp() {
        assertEquals(14, DesignTokens.Type.MIN_SP)
        for (r in DesignTokens.Type.all) {
            assertTrue("${r.name} je ${r.sizeSp} sp, ispod 14", r.sizeSp >= DesignTokens.Type.MIN_SP)
        }
    }

    @Test
    fun story03_spacingRoundedAndComponentsMatchDesignMd() {
        fun dp(sec: String, key: String): Int =
            Regex("""^\s+'?$key'?: (\d+)dp""").let { re -> section(sec).firstNotNullOf { re.find(it) }.groupValues[1].toInt() }
        assertEquals(dp("spacing", "1"), DesignTokens.Spacing.S1)
        assertEquals(dp("spacing", "2"), DesignTokens.Spacing.S2)
        assertEquals(dp("spacing", "3"), DesignTokens.Spacing.S3)
        assertEquals(dp("spacing", "4"), DesignTokens.Spacing.S4)
        assertEquals(dp("spacing", "5"), DesignTokens.Spacing.S5)
        assertEquals(dp("spacing", "6"), DesignTokens.Spacing.S6)
        assertEquals(dp("spacing", "7"), DesignTokens.Spacing.S7)
        assertEquals(dp("spacing", "8"), DesignTokens.Spacing.S8)
        assertEquals(dp("spacing", "card-gap"), DesignTokens.Spacing.CARD_GAP)
        assertEquals(dp("spacing", "safe-x"), DesignTokens.Spacing.SAFE_X)
        assertEquals(dp("spacing", "safe-y"), DesignTokens.Spacing.SAFE_Y)
        assertEquals(48, DesignTokens.Spacing.SAFE_X)
        assertEquals(27, DesignTokens.Spacing.SAFE_Y)
        assertEquals(dp("rounded", "sm"), DesignTokens.Rounded.SM)
        assertEquals(dp("rounded", "md"), DesignTokens.Rounded.MD)
        assertEquals(dp("rounded", "lg"), DesignTokens.Rounded.LG)
        assertEquals(dp("rounded", "xl"), DesignTokens.Rounded.XL)
        assertEquals(dp("rounded", "full"), DesignTokens.Rounded.FULL)

        val components = section("components").joinToString("\n")
        fun comp(name: String, key: String): String =
            Regex("""(?s)\n  $name:\n(.*?)(\n  \S|$)""").find("\n" + components)!!.groupValues[1]
                .lines().first { it.trim().startsWith("$key:") }.substringAfter(":").trim().trim('\'')
        assertEquals(comp("focus-ring", "width"), "${DesignTokens.FocusRing.WIDTH_DP}dp")
        assertEquals(comp("focus-ring", "scale").toFloat(), DesignTokens.FocusRing.SCALE)
        assertEquals(comp("focus-ring", "duration"), "${DesignTokens.FocusRing.DURATION_MS}ms")
        assertEquals(comp("button-primary", "height"), "${DesignTokens.ButtonPrimary.HEIGHT_DP}dp")
        assertEquals(comp("button-primary", "minWidth"), "${DesignTokens.ButtonPrimary.MIN_WIDTH_DP}dp")
        assertEquals(comp("button-secondary", "height"), "${DesignTokens.ButtonSecondary.HEIGHT_DP}dp")
        assertEquals(comp("poster-card", "width"), "${DesignTokens.PosterCard.WIDTH_DP}dp")
        assertEquals(comp("poster-card", "aspect"), "2:3")
        assertEquals(comp("poster-card", "logo"), "${DesignTokens.PosterCard.LOGO_DP}dp")
        assertEquals(comp("poster-card", "installed-dot"), "${DesignTokens.PosterCard.INSTALLED_DOT_DP}dp")
        assertEquals(comp("poster-card", "logo-scrim").toFloat(), DesignTokens.PosterCard.LOGO_SCRIM)
        assertEquals(comp("poster-card", "not-installed-alpha").toFloat(), DesignTokens.PosterCard.NOT_INSTALLED_ALPHA)
        assertEquals(comp("focus-ring", "lift"), "${DesignTokens.FocusRing.LIFT_DP}dp")
        assertEquals(comp("focus-ring", "glow"), "${DesignTokens.FocusRing.GLOW_DP}dp")
        assertEquals(comp("focus-ring", "unfocused-brightness").toFloat(), DesignTokens.FocusRing.UNFOCUSED_BRIGHTNESS)
        assertEquals(comp("query-bar", "height"), "${DesignTokens.QueryBar.HEIGHT_DP}dp")
        assertEquals(comp("title-panel", "overview-lines").toInt(), DesignTokens.TitlePanel.OVERVIEW_LINES)
        assertEquals(comp("title-panel", "badge"), "${DesignTokens.TitlePanel.BADGE_DP}dp")
        assertEquals(comp("hero", "backdrop"), DesignTokens.Hero.BACKDROP_SIZE)
        assertEquals(comp("hero", "overview-lines").toInt(), DesignTokens.Hero.OVERVIEW_LINES)
        assertEquals(comp("hero", "overview-width"), "${DesignTokens.Hero.OVERVIEW_WIDTH_DP}dp")
        assertEquals(comp("hero", "fallback-poster"), "${DesignTokens.Hero.FALLBACK_POSTER_DP}dp")
        assertEquals(comp("search-backdrop", "image"), DesignTokens.SearchBackdrop.IMAGE_SIZE)
        assertEquals(comp("search-backdrop", "height").toFloat(), DesignTokens.SearchBackdrop.HEIGHT_FRACTION)
        assertEquals(comp("search-backdrop", "left-fade-end").toFloat(), DesignTokens.SearchBackdrop.LEFT_FADE_END)
        assertEquals(comp("search-backdrop", "top-band"), "${DesignTokens.SearchBackdrop.TOP_BAND_DP}dp")
        assertEquals(comp("chip", "height"), "${DesignTokens.Chip.HEIGHT_DP}dp")
        assertEquals(comp("settings-row", "height"), "${DesignTokens.SettingsRow.HEIGHT_DP}dp")
        assertEquals(comp("phone-qr", "card"), "${DesignTokens.PhoneQr.CARD_DP}dp")
        assertEquals(comp("phone-qr", "countdown-bar"), "${DesignTokens.PhoneQr.COUNTDOWN_BAR_DP}dp")
        assertEquals(2f / 3f, DesignTokens.PosterCard.ASPECT)
    }

    @Test
    fun premium_motionMatchesDesignMd() {
        val motion = section("motion")
        fun ms(key: String): Int = Regex("""^\s+$key: (\d+)ms""").let { re -> motion.firstNotNullOf { re.find(it) }.groupValues[1].toInt() }
        assertEquals(ms("focus"), DesignTokens.Motion.FOCUS_MS)
        assertEquals(ms("settle"), DesignTokens.Motion.SETTLE_MS)
        assertEquals(ms("backdrop-fade"), DesignTokens.Motion.BACKDROP_FADE_MS)
        assertEquals(ms("panel-fade"), DesignTokens.Motion.PANEL_FADE_MS)
        assertEquals(ms("poster-fade"), DesignTokens.Motion.POSTER_FADE_MS)
        assertEquals(ms("screen-fade"), DesignTokens.Motion.SCREEN_FADE_MS)
        assertEquals(ms("skeleton-pulse"), DesignTokens.Motion.SKELETON_PULSE_MS)
        assertTrue(motion.any { it.trim() == "screen-offset: ${DesignTokens.Motion.SCREEN_OFFSET_DP}dp" })
        assertTrue(motion.any { it.trim() == "easing: 'FastOutSlowIn'" })
    }

    @Test
    fun premium_focusRingIsGold25dp108And200ms() {
        // UX-DR2, premium v2 (Aleksandar #239, odluka 1): zlatni okvir 2,5 dp + uvećanje 1,08, 200 ms; okvir i uvećanje zajedno.
        assertEquals(2.5f, DesignTokens.FocusRing.WIDTH_DP)
        assertEquals(1.08f, DesignTokens.FocusRing.SCALE)
        assertEquals(200, DesignTokens.FocusRing.DURATION_MS)
        assertEquals(0xFFE3C27A, DesignTokens.Colors.ACCENT)
        assertTrue("sjaj je zlatna sa 35 %", DesignTokens.Colors.ACCENT_GLOW == 0x59E3C27AL)
    }

    @Test
    fun premium_backdropNeverAboveW1280() {
        // Brief #239: MediaTek ARM32 TV dekodira najviše w1280; manje veličine samo kad je slika manja na ekranu.
        val allowed = listOf("w780", "w1280")
        assertTrue(DesignTokens.Hero.BACKDROP_SIZE in allowed)
        assertTrue(DesignTokens.SearchBackdrop.IMAGE_SIZE in allowed)
        assertEquals("w1280", rs.agoga.tvfinder.domain.model.TmdbImages.BACKDROP_MAX)
        assertEquals("https://image.tmdb.org/t/p/w1280/b.jpg", rs.agoga.tvfinder.domain.model.TmdbImages.backdrop("/b.jpg"))
        assertEquals(null, rs.agoga.tvfinder.domain.model.TmdbImages.backdrop(null))
    }
}
