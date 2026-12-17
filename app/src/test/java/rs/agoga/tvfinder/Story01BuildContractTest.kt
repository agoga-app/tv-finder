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
 * Fajlovi koje test čita su deklarisani kao ulazi Test zadatka u app/build.gradle.kts.
 */
class Story01BuildContractTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun parse(path: String): Element {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return factory.newDocumentBuilder().parse(File(path)).documentElement
    }

    private val manifest: Element by lazy { parse("src/main/AndroidManifest.xml") }

    private fun application(): Element =
        manifest.getElementsByTagName("application").item(0) as Element

    private fun Element.children(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun Element.androidAttr(name: String): String = getAttributeNS(androidNs, name)

    /** Kod skripta bez linijskih i blok komentara. */
    private fun code(path: String): String =
        File(path).readText()
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            .lines()
            .joinToString("\n") { it.substringBefore("//") }

    /** Tela svih blokova `name { ... }` sa uparenim zagradama. */
    private fun blocks(text: String, name: String): List<String> =
        Regex("""\b$name\s*\{""").findAll(text).map { match ->
            var depth = 1
            var i = match.range.last + 1
            while (i < text.length && depth > 0) {
                when (text[i]) {
                    '{' -> depth++
                    '}' -> depth--
                }
                i++
            }
            text.substring(match.range.last + 1, i - 1)
        }.toList()

    @Test
    fun story01_manifestDisablesBackupAndCleartext() {
        assertEquals("false", application().androidAttr("allowBackup"))
        assertEquals("false", application().androidAttr("usesCleartextTraffic"))
    }

    @Test
    fun story01_noBackupAndNoDeviceTransfer() {
        // Review N1: allowBackup=false pri targetSdk 31+ ne zaustavlja prenos uređaj-na-uređaj.
        assertEquals("false", application().androidAttr("fullBackupContent"))
        assertEquals("@xml/data_extraction_rules", application().androidAttr("dataExtractionRules"))
        val rules = parse("src/main/res/xml/data_extraction_rules.xml")
        val allDomains = setOf("root", "file", "database", "sharedpref", "external")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val elements = rules.children(section)
            assertEquals("Mora postojati tačno jedan <$section>", 1, elements.size)
            val el = elements.single()
            assertTrue("<$section> ne sme imati <include>", el.children("include").isEmpty())
            val excluded = el.children("exclude")
                .filter { it.getAttribute("path") == "." }
                .map { it.getAttribute("domain") }
                .toSet()
            assertEquals("<$section> mora isključiti sve domene", allDomains, excluded)
        }
    }

    @Test
    fun story01_mainActivityHasLeanbackLauncherIntentFilter() {
        // Review S2: MAIN i LEANBACK_LAUNCHER moraju biti u istom intent-filteru jedine Activity.
        val activities = manifest.children("activity")
        assertEquals(listOf(".MainActivity"), activities.map { it.androidAttr("name") })
        val launcherFilter = activities.single().children("intent-filter").any { filter ->
            filter.children("action").any { it.androidAttr("name") == "android.intent.action.MAIN" } &&
                filter.children("category").any {
                    it.androidAttr("name") == "android.intent.category.LEANBACK_LAUNCHER"
                }
        }
        assertTrue("MainActivity mora imati intent-filter sa MAIN i LEANBACK_LAUNCHER", launcherFilter)
    }

    @Test
    fun story01_manifestRequestsOnlyApprovedPermissions() {
        // AD-14: u izvornom manifestu je dozvoljen samo INTERNET; RECORD_AUDIO je ponovo zabranjen (MAN-03, §12.0,
        // glas odložen #228). Izuzetak DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION postoji samo u spojenom manifestu
        // (MAN-03, 0.2), pa ovde nije dozvoljen (review S4).
        val allowed = setOf("android.permission.INTERNET")
        val requested = manifest.children("uses-permission").map { it.androidAttr("name") }
        assertTrue("Nedozvoljene dozvole: ${requested - allowed}", (requested - allowed).isEmpty())
    }

    @Test
    fun story01_debugBuildHasOwnIdAndName() {
        val main = File("src/main/res/values/strings.xml").readText()
        val debug = File("src/debug/res/values/strings.xml").readText()
        assertTrue(main.contains("<string name=\"app_name\">TV Finder</string>"))
        assertTrue(debug.contains("<string name=\"app_name\">TV Finder (debug)</string>"))
        // Review S3: sufiks mora biti baš u debug bloku, a ne bilo gde u fajlu.
        val script = code("build.gradle.kts")
        assertTrue(
            "applicationIdSuffix \".debug\" mora biti u debug { } bloku",
            blocks(script, "debug").any {
                Regex("""applicationIdSuffix\s*=\s*"\.debug"""").containsMatchIn(it)
            },
        )
        assertEquals(
            "applicationIdSuffix sme da postoji samo u debug bloku",
            1,
            Regex("""applicationIdSuffix""").findAll(script).count(),
        )
    }

    @Test
    fun story01_sdkLevelsMatchAd13() {
        // AD-13 (#086, #089): compileSdk 37.1 u AGP 9 obliku, targetSdk 36, minSdk 28.
        val app = code("build.gradle.kts")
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
        // AD-13: nijedan build skript ne nosi verziju zavisnosti.
        val versionLiteral = Regex("""["'][\w.\-]+:[\w.\-]+:\d[^"']*["']|version\s*\(?\s*["']\d""")
        for (path in listOf("build.gradle.kts", "../build.gradle.kts", "../settings.gradle.kts")) {
            assertFalse("Verzija u $path", versionLiteral.containsMatchIn(code(path)))
        }
    }

    @Test
    fun story01_kotlinAndroidPluginIsNotUsed() {
        // AD-13: AGP 9 ugrađeni Kotlin; kotlin-android ni direktno ni preko kataloga (Murat #102, N3).
        for (path in listOf("build.gradle.kts", "../build.gradle.kts", "../settings.gradle.kts")) {
            val text = code(path)
            assertFalse("org.jetbrains.kotlin.android u $path", text.contains("org.jetbrains.kotlin.android"))
            assertFalse("kotlin(\"android\") u $path", text.contains("kotlin(\"android\")"))
            assertFalse("libs.plugins.kotlin.android u $path", text.contains("kotlin.android"))
        }
        val catalog = File("../gradle/libs.versions.toml").readLines()
            .joinToString("\n") { it.substringBefore("#") }
        assertFalse("kotlin-android u katalogu", catalog.contains("org.jetbrains.kotlin.android"))
        assertFalse(
            "kotlin-android alias u katalogu",
            Regex("""^\s*kotlin-android\s*=""", RegexOption.MULTILINE).containsMatchIn(catalog),
        )
    }

    @Test
    fun story01_onlyGoogleAndMavenCentralRepositories() {
        // AD-13, Bobyjev uslov 2 (review N2): svaki repositories { } blok sme da ima tačno google() i mavenCentral().
        for (path in listOf("../settings.gradle.kts", "../build.gradle.kts", "build.gradle.kts")) {
            for (body in blocks(code(path), "repositories")) {
                val rest = body.replace("google()", "").replace("mavenCentral()", "").trim()
                assertTrue("Nedozvoljen repozitorijum u $path: $rest", rest.isEmpty())
            }
        }
        assertEquals(
            "settings mora imati repositories u pluginManagement i dependencyResolutionManagement",
            2,
            blocks(code("../settings.gradle.kts"), "repositories").size,
        )
    }

    @Test
    fun story01_projectRepositoriesAreForbidden() {
        // Murat #102, N4: modul ne sme da doda svoj repozitorijum.
        assertTrue(
            Regex("""repositoriesMode\.set\(\s*RepositoriesMode\.FAIL_ON_PROJECT_REPOS\s*\)""")
                .containsMatchIn(code("../settings.gradle.kts")),
        )
    }

    @Test
    fun man03_mergedManifestCheckAllowsOnlyInternetAndTheInternalReceiverPermission() {
        // MAN-03 (Murat #247 §3 #9, Boby #250): provera spojenog manifesta ponovo obara RECORD_AUDIO.
        val script = code("build.gradle.kts")
        val task = script.substringAfter("abstract class CheckMergedManifestTask").substringBefore("androidComponents {")
        val allowedBlock = Regex("""val allowed = setOf\((.*?)\n\s*\)""", RegexOption.DOT_MATCHES_ALL).find(task)!!.groupValues[1]
        val allowed = Regex(""""([^"]+)"""").findAll(allowedBlock).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("android.permission.INTERNET", "\${applicationId.get()}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"), allowed)
        assertFalse("RECORD_AUDIO se ne sme dozvoliti nigde u proveri", task.contains("RECORD_AUDIO"))
    }
}
