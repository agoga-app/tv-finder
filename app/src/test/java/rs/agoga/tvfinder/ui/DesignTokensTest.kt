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
        val doc = mutableMapOf<String, Triple<Int, Int, Float>>()
        var role: String? = null
        var size = 0
        var weight = 0
        for (line in lines) {
            Regex("""^  (\w+):$""").find(line)?.let { role = it.groupValues[1] }
            Regex("""fontSize: (\d+)sp""").find(line)?.let { size = it.groupValues[1].toInt() }
            Regex("""fontWeight: (\d+)""").find(line)?.let { weight = it.groupValues[1].toInt() }
            Regex("""lineHeight: ([\d.]+)""").find(line)?.let { doc[role!!] = Triple(size, weight, it.groupValues[1].toFloat()) }
        }
        assertEquals(DesignTokens.Type.all.map { it.name }.toSet(), doc.keys)
        for (r in DesignTokens.Type.all) {
            assertEquals("uloga ${r.name}", doc.getValue(r.name), Triple(r.sizeSp, r.weight, r.lineHeight))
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
        assertEquals(dp("spacing", "safe-x"), DesignTokens.Spacing.SAFE_X)
        assertEquals(dp("spacing", "safe-y"), DesignTokens.Spacing.SAFE_Y)
        assertEquals(48, DesignTokens.Spacing.SAFE_X)
        assertEquals(27, DesignTokens.Spacing.SAFE_Y)
        assertEquals(dp("rounded", "sm"), DesignTokens.Rounded.SM)
        assertEquals(dp("rounded", "md"), DesignTokens.Rounded.MD)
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
        assertEquals(2f / 3f, DesignTokens.PosterCard.ASPECT)
    }

    @Test
    fun story03_focusRingIsYellow3dp106And150ms() {
        // UX-DR2, kriterijum 0.3: žuti okvir 3 dp + uvećanje 1,06, 150 ms.
        assertEquals(3, DesignTokens.FocusRing.WIDTH_DP)
        assertEquals(1.06f, DesignTokens.FocusRing.SCALE)
        assertEquals(150, DesignTokens.FocusRing.DURATION_MS)
        assertEquals(0xFFFFC94D, DesignTokens.Colors.ACCENT)
    }
}
