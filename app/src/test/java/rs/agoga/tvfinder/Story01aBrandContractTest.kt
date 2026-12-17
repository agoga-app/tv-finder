package rs.agoga.tvfinder

import java.io.DataInputStream
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Priča 0.1a: Agoga logo na baneru i ikoni (FR-15, docs/02-ux/BRAND.md).
 * Pikseli (znak, sigurna ivica, ponovljivost) se proveravaju u tools/tests/test_brand_assets.py;
 * ovde su manifest, teme i prisustvo resursa u očekivanim gustinama.
 */
class Story01aBrandContractTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"
    private val densities = mapOf("mdpi" to 1.0, "hdpi" to 1.5, "xhdpi" to 2.0, "xxhdpi" to 3.0, "xxxhdpi" to 4.0)

    private fun parse(path: String): Element {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return factory.newDocumentBuilder().parse(File(path)).documentElement
    }

    private fun Element.children(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    /** Širina i visina iz IHDR zaglavlja PNG-a. */
    private fun pngSize(file: File): Pair<Int, Int> =
        DataInputStream(file.inputStream()).use { input ->
            val header = ByteArray(16)
            input.readFully(header)
            assertEquals("nije PNG: $file", 0x89.toByte(), header[0])
            input.readInt() to input.readInt()
        }

    private val manifest by lazy { parse("src/main/AndroidManifest.xml") }
    private val application by lazy { manifest.children("application").single() }

    @Test
    fun story01a_manifestHasBannerAndIcon() {
        assertEquals("@drawable/banner", application.getAttributeNS(androidNs, "banner"))
        assertEquals("@mipmap/ic_launcher", application.getAttributeNS(androidNs, "icon"))
        assertEquals("@string/app_name", application.getAttributeNS(androidNs, "label"))
        assertFalse("stari privremeni baner mora biti uklonjen", File("src/main/res/drawable/tv_banner.xml").exists())
    }

    @Test
    fun story01a_bannerIsExactly320x180InXhdpi() {
        val banner = File("src/main/res/drawable-xhdpi/banner.png")
        assertTrue(banner.isFile)
        assertEquals(320 to 180, pngSize(banner))
        val others = File("src/main/res").listFiles()!!.filter { it.name.startsWith("drawable") && it.name != "drawable-xhdpi" }
            .flatMap { it.listFiles()!!.toList() }.filter { it.nameWithoutExtension == "banner" }
        assertTrue("baner postoji samo u xhdpi (BRAND.md §1): $others", others.isEmpty())
    }

    @Test
    fun story01a_adaptiveIconHasBackgroundForegroundMonochrome() {
        val icon = parse("src/main/res/mipmap-anydpi-v26/ic_launcher.xml")
        assertEquals("adaptive-icon", icon.tagName)
        assertEquals("@color/ic_launcher_background", icon.children("background").single().getAttributeNS(androidNs, "drawable"))
        assertEquals("@mipmap/ic_launcher_foreground", icon.children("foreground").single().getAttributeNS(androidNs, "drawable"))
        assertEquals("@mipmap/ic_launcher_foreground", icon.children("monochrome").single().getAttributeNS(androidNs, "drawable"))
        val colors = File("src/main/res/values/colors.xml").readText()
        assertTrue(Regex("""<color name="ic_launcher_background">#FF000000</color>""").containsMatchIn(colors))
    }

    @Test
    fun story01a_iconResourcesExistInAllDensities() {
        for ((density, scale) in densities) {
            val fg = File("src/main/res/mipmap-$density/ic_launcher_foreground.png")
            val legacy = File("src/main/res/mipmap-$density/ic_launcher.png")
            val logo = File("src/main/res/drawable-$density/logo_agoga.png")
            assertEquals(density, Math.round(108 * scale).toInt().let { it to it }, pngSize(fg))
            assertEquals(density, Math.round(48 * scale).toInt().let { it to it }, pngSize(legacy))
            assertEquals(density, Math.round(20 * scale).toInt(), pngSize(logo).second)
        }
    }

    @Test
    fun story01a_splashWithoutLibraryOnBlack() {
        // Bez androidx.core:core-splashscreen (Boby #137): sistemski splash na 12+, početna tema ispod 12.
        val activity = manifest.children("activity").single()
        assertEquals("@style/Theme.TvFinder.Starting", activity.getAttributeNS(androidNs, "theme"))
        val themes = File("src/main/res/values/themes.xml").readText()
        assertTrue(themes.contains("""<style name="Theme.TvFinder.Starting""""))
        assertTrue(themes.contains("@drawable/splash_background"))
        // Sally #157: i ispod Androida 12 isti splash_icon (znak 150 dp), ne foreground od 56 dp.
        val preS = parse("src/main/res/drawable/splash_background.xml")
        val bitmaps = preS.children("bitmap").map { it.getAttributeNS(androidNs, "src") }
        assertEquals(listOf("@drawable/splash_icon"), bitmaps)
        assertEquals("center", preS.children("bitmap").single().getAttributeNS(androidNs, "gravity"))
        val v31 = File("src/main/res/values-v31/themes.xml").readText()
        assertTrue(v31.contains("""<item name="android:windowSplashScreenBackground">@color/splash_background</item>"""))
        // Recenzent #145 N1: poseban splash_icon (288 dp platno), ne foreground od 108 dp koji bi sistem uvećao.
        assertTrue(v31.contains("""<item name="android:windowSplashScreenAnimatedIcon">@drawable/splash_icon</item>"""))
        for (density in listOf("mdpi", "hdpi", "xhdpi")) {
            val scale = densities.getValue(density)
            val icon = File("src/main/res/drawable-$density/splash_icon.png")
            assertEquals(density, Math.round(288 * scale).toInt().let { it to it }, pngSize(icon))
        }
        val activityCode = File("src/main/java/rs/agoga/tvfinder/MainActivity.kt").readText()
        val setTheme = activityCode.indexOf("setTheme(R.style.Theme_TvFinder)")
        val superCall = activityCode.indexOf("super.onCreate(")
        assertTrue("MainActivity mora vratiti glavnu temu pre super.onCreate", setTheme in 0 until superCall)
        assertFalse("splash se ne zadržava veštački", activityCode.contains("setKeepOnScreenCondition"))
        val catalog = File("../gradle/libs.versions.toml").readText()
        assertFalse("bez core-splashscreen biblioteke", catalog.contains("splashscreen"))
    }

    @Test
    fun story01a_noWhiteFlashAfterSplash() {
        // Murat #149 N1: posle crnog splasha prvi ekran je tamna pozadina iz DESIGN.md ({colors.bg}, v2 #0C0E11), ne bela.
        val colors = File("src/main/res/values/colors.xml").readText()
        assertTrue(colors.contains("""<color name="app_background">#FF0C0E11</color>"""))
        for (path in listOf("src/main/res/values/themes.xml", "src/main/res/values-v31/themes.xml")) {
            val themes = File(path).readText()
            val main = Regex("""<style name="Theme\.TvFinder"[^>]*>(.*?)</style>""", RegexOption.DOT_MATCHES_ALL).find(themes)
            assertTrue("$path: Theme.TvFinder mora imati telo sa pozadinom", main != null)
            assertTrue(path, main!!.groupValues[1].contains("""<item name="android:windowBackground">@color/app_background</item>"""))
        }
        // Priča 0.3: privremena šema iz MainActivity zamenjena je temom iz DESIGN.md (ui/theme); ista pozadina.
        val activity = File("src/main/java/rs/agoga/tvfinder/MainActivity.kt").readText()
        assertTrue("prvi ekran je u temi TvFinderTheme", activity.contains("TvFinderTheme {"))
        val theme = File("src/main/java/rs/agoga/tvfinder/ui/theme/Theme.kt").readText()
        assertTrue(Regex("""MaterialTheme\(\s*colorScheme\s*=\s*AppColorScheme""").containsMatchIn(theme))
        assertTrue(theme.contains("darkColorScheme("))
        assertTrue(Regex("""background\s*=\s*AppColors\.bg""").containsMatchIn(theme))
        assertTrue(Regex("""surface\s*=\s*AppColors\.bg""").containsMatchIn(theme))
        assertTrue(theme.contains("val bg = Color(DesignTokens.Colors.BG)"))
        val tokens = File("src/main/java/rs/agoga/tvfinder/ui/theme/DesignTokens.kt").readText()
        assertTrue(tokens.contains("const val BG = 0xFF0C0E11"))
        assertFalse("bez nove zavisnosti", File("../gradle/libs.versions.toml").readText().contains("material3\""))
    }

    @Test
    fun story01a_appNameUnchanged() {
        assertTrue(File("src/main/res/values/strings.xml").readText().contains("<string name=\"app_name\">TV Finder</string>"))
        assertTrue(File("src/debug/res/values/strings.xml").readText().contains("<string name=\"app_name\">TV Finder (debug)</string>"))
    }
}
