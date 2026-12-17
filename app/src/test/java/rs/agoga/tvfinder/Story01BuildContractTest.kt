package rs.agoga.tvfinder

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Priča 0.1: JVM test koji dokazuje da testDebugUnitTest stvarno radi (test plan §5),
 * i čuva ugovor iz kriterijuma prihvatanja 0.1 i AD-13/AD-14 nad izvornim fajlovima.
 * Test plan za 0.1 nema ID scenarija; MAN-01..03 dolaze u 0.2 i 0.4.
 */
class Story01BuildContractTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"

    private val manifest: Element by lazy {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        factory.newDocumentBuilder().parse(File("src/main/AndroidManifest.xml")).documentElement
    }

    private fun application(): Element =
        manifest.getElementsByTagName("application").item(0) as Element

    @Test
    fun story01_manifestDisablesBackupAndCleartext() {
        assertEquals("false", application().getAttributeNS(androidNs, "allowBackup"))
        assertEquals("false", application().getAttributeNS(androidNs, "usesCleartextTraffic"))
    }

    @Test
    fun story01_mainActivityHasLeanbackLauncherCategory() {
        val categories = manifest.getElementsByTagName("category")
        val names = (0 until categories.length).map {
            (categories.item(it) as Element).getAttributeNS(androidNs, "name")
        }
        assertTrue(
            "MainActivity mora imati LEANBACK_LAUNCHER kategoriju",
            "android.intent.category.LEANBACK_LAUNCHER" in names,
        )
        val activities = manifest.getElementsByTagName("activity")
        val activityNames = (0 until activities.length).map {
            (activities.item(it) as Element).getAttributeNS(androidNs, "name")
        }
        assertEquals(listOf(".MainActivity"), activityNames)
    }

    @Test
    fun story01_manifestRequestsOnlyApprovedPermissions() {
        // AD-14 (#086): dozvoljene su tačno INTERNET, RECORD_AUDIO i interna dozvola koju dodaje androidx.core;
        // 0.1 ne traži nijednu. Spojeni manifest release builda proverava MAN-03 u priči 0.2.
        val allowed = setOf(
            "android.permission.INTERNET",
            "android.permission.RECORD_AUDIO",
            "rs.agoga.tvfinder.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            "rs.agoga.tvfinder.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        )
        val perms = manifest.getElementsByTagName("uses-permission")
        val requested = (0 until perms.length).map {
            (perms.item(it) as Element).getAttributeNS(androidNs, "name")
        }
        assertTrue("Nedozvoljene dozvole: ${requested - allowed}", (requested - allowed).isEmpty())
        assertFalse(requested.contains("android.permission.QUERY_ALL_PACKAGES"))
    }

    @Test
    fun story01_debugBuildHasOwnName() {
        val main = File("src/main/res/values/strings.xml").readText()
        val debug = File("src/debug/res/values/strings.xml").readText()
        assertTrue(main.contains("<string name=\"app_name\">TV Finder</string>"))
        assertTrue(debug.contains("<string name=\"app_name\">TV Finder (debug)</string>"))
        assertTrue(
            File("build.gradle.kts").readText().contains("applicationIdSuffix = \".debug\""),
        )
    }

    @Test
    fun story01_sdkLevelsMatchAd13() {
        // AD-13 (#086, #089): compileSdk 37.1 u AGP 9 obliku, targetSdk 36, minSdk 28.
        val app = File("build.gradle.kts").readText()
        assertTrue(
            "compileSdk mora biti 37.1 u AGP 9 obliku",
            Regex("""compileSdk\s*\{\s*version\s*=\s*release\(37\)\s*\{\s*minorApiLevel\s*=\s*1\s*}\s*}""")
                .containsMatchIn(app),
        )
        assertTrue(Regex("""targetSdk\s*=\s*36\b""").containsMatchIn(app))
        assertTrue(Regex("""minSdk\s*=\s*28\b""").containsMatchIn(app))
        // AGP ne sme sam da preuzima SDK platforme; instalira ih Boby preko sdkmanager-a.
        assertTrue(File("../gradle.properties").readText().contains("android.builder.sdkDownload=false"))
    }

    @Test
    fun story01_versionsLiveOnlyInVersionCatalog() {
        // AD-13: nijedan build skript ne nosi verziju zavisnosti; ne primenjuje se kotlin-android.
        val scripts = listOf(File("build.gradle.kts"), File("../build.gradle.kts"), File("../settings.gradle.kts"))
        val versionLiteral = Regex("""["'][\w.\-]+:[\w.\-]+:\d[^"']*["']|version\s*\(?\s*["']\d""")
        for (script in scripts) {
            // Komentari se ne gledaju; proverava se samo kod build skripta.
            val text = script.readLines().filterNot { it.trimStart().startsWith("//") }.joinToString("\n")
            assertFalse("Verzija u ${script.path}", versionLiteral.containsMatchIn(text))
            assertFalse("kotlin-android u ${script.path}", text.contains("org.jetbrains.kotlin.android"))
            assertFalse("kotlin(\"android\") u ${script.path}", text.contains("kotlin(\"android\")"))
        }
    }

    @Test
    fun story01_onlyGoogleAndMavenCentralRepositories() {
        // AD-13, Bobyjev uslov 2.
        val settings = File("../settings.gradle.kts").readText()
        val repos = Regex("""^\s*(\w+)\(\)\s*$""", RegexOption.MULTILINE)
            .findAll(settings.substringAfter("pluginManagement"))
            .map { it.groupValues[1] }
            .filter { it != "google" && it != "mavenCentral" }
            .toList()
        assertTrue("Nedozvoljeni repozitorijumi: $repos", repos.isEmpty())
        assertFalse(settings.contains("jitpack", ignoreCase = true))
        assertFalse(settings.contains("maven("))
    }
}
