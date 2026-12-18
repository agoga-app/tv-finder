package rs.agoga.tvfinder

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Priča 0.2 (deo bez TV-a): ugovor release builda nad izvornim fajlovima.
 * Spojeni manifest gotovog release builda proverava Gradle zadatak checkReleaseMergedManifest (MAN-03 deo za dozvole);
 * tajne u stablu, istoriji i APK-u proverava tools/check-secrets.py (KEY-01, KEY-02).
 */
class Story02ReleaseContractTest {

    private fun code(path: String): String =
        File(path).readText()
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            .lines()
            .joinToString("\n") { it.substringBefore("//") }

    private fun block(text: String, name: String): String {
        val match = Regex("""\b$name\s*\{""").find(text) ?: return ""
        var depth = 1
        var i = match.range.last + 1
        while (i < text.length && depth > 0) {
            when (text[i]) {
                '{' -> depth++
                '}' -> depth--
            }
            i++
        }
        return text.substring(match.range.last + 1, i - 1)
    }

    private val script by lazy { code("build.gradle.kts") }

    @Test
    fun story02_releaseUsesR8() {
        val release = block(block(script, "buildTypes"), "release")
        assertTrue("R8 mora biti uključen u release", Regex("""isMinifyEnabled\s*=\s*true""").containsMatchIn(release))
        assertTrue(Regex("""isShrinkResources\s*=\s*true""").containsMatchIn(release))
        assertTrue(release.contains("proguard-android-optimize.txt"))
        assertTrue(File("proguard-rules.pro").isFile)
    }

    @Test
    fun story02_signingReadsOnlyGradleProperties() {
        // AD-13: putanja i lozinke dolaze samo iz ~/.gradle/gradle.properties, nikad iz koda ili fajla projekta.
        for (name in listOf("storeFile", "storePassword", "keyAlias", "keyPassword")) {
            assertTrue("nema svojstva $name", script.contains("\"$name\""))
        }
        assertTrue(
            "svojstva se čitaju kao tvfinder.release.* iz Gradle svojstava",
            Regex("""providers\.gradleProperty\("tvfinder\.release\.\$""").containsMatchIn(script),
        )
        assertFalse("lozinka ne sme biti literal", Regex("""(storePassword|keyPassword)\s*=\s*"""").containsMatchIn(script))
        assertFalse("putanja keystore-a ne sme biti literal", Regex("""\.(jks|keystore)"""").containsMatchIn(script))
        val projectProps = File("../gradle.properties").readText()
        assertFalse("svojstva potpisa ne idu u gradle.properties projekta", projectProps.contains("tvfinder.release."))
    }

    @Test
    fun story02_versionCodeIsPositiveLiteral() {
        // AD-13: versionCode se ručno povećava pre svake instalacije na TV (postupak u app/README.md).
        val match = Regex("""versionCode\s*=\s*(\d+)""").find(script)
        assertTrue("versionCode mora biti ceo broj u build.gradle.kts", match != null)
        assertTrue(match!!.groupValues[1].toInt() >= 1)
        assertEquals("versionCode sme da postoji na jednom mestu", 1, Regex("""versionCode\s*=""").findAll(script).count())
        assertTrue(File("README.md").readText().contains("versionCode"))
    }

    @Test
    fun story02_releaseManifestCheckRunsBeforePackagingAndBundle() {
        // Review S5/S6: provera je vezana za packageRelease (od njega zavise assembleRelease i installRelease),
        // bundleRelease i check; vezu u grafu zadataka dodatno potvrđuje gate sa --dry-run.
        assertTrue(script.contains("SingleArtifact.MERGED_MANIFEST"))
        assertTrue(script.contains("DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"))
        assertTrue(
            "checkReleaseMergedManifest mora biti zavisnost packageRelease, bundleRelease i check",
            Regex(
                """tasks\.matching\s*\{\s*it\.name\s+in\s+setOf\(\s*"packageRelease"\s*,\s*"bundleRelease"\s*,\s*"check"\s*\)\s*}""" +
                    """\s*\.configureEach\s*\{\s*dependsOn\(\s*check\s*\)\s*}""",
            ).containsMatchIn(script),
        )
    }

    @Test
    fun story02_mergedManifestCheckRejectsCleartextConfigAndDebuggable() {
        // Murat #122 N3 i N5: networkSecurityConfig i debuggable=true obaraju proveru spojenog manifesta.
        val task = block(script, "abstract class CheckMergedManifestTask : DefaultTask\\(\\)")
        assertTrue(Regex("""getAttributeNS\(ns,\s*"networkSecurityConfig"\)""").containsMatchIn(task))
        assertTrue(Regex("""getAttributeNS\(ns,\s*"debuggable"\)""").containsMatchIn(task))
    }

    @Test
    fun story02_releaseIsNeverSignedWithDebugKey() {
        // Murat #122 N4: bez keystore svojstava release ostaje nepotpisan; debug potpis nikad.
        val release = block(block(script, "buildTypes"), "release")
        assertTrue(Regex("""signingConfig\s*=\s*releaseSigning\s*$""", RegexOption.MULTILINE).containsMatchIn(release))
        for (forbidden in listOf("getByName(\"debug\")", "signingConfigs[\"debug\"]", "signingConfigs.debug", "debug.keystore")) {
            assertFalse("zabranjeno u build skripti: $forbidden", script.contains(forbidden))
        }
        val guard = block(script, "finalizeDsl")
        assertTrue("finalizeDsl mora da odbije release potpisan bilo čim osim release ključem", guard.contains("signingConfig"))
    }

    @Test
    fun story02_releaseIsNotDebuggable() {
        val release = block(block(script, "buildTypes"), "release")
        assertFalse(Regex("""is(Jni)?Debuggable\s*=\s*true""").containsMatchIn(release))
        assertTrue("finalizeDsl mora da odbije debuggable release", block(script, "finalizeDsl").contains("isDebuggable"))
    }

    @Test
    fun story02_noBuildConfigFields() {
        // KEY-02 i AD-1 (review S4): nema BuildConfig polja, pa ključ ne može tuda da uđe u APK.
        // N8 (#250): BuildConfig je uključen samo zbog VERSION_NAME u User-Agent-u; sopstvena polja i dalje ne.
        assertFalse(script.contains("buildConfigField"))
        assertFalse(script.contains("resValue"))
    }

    @Test
    fun m5_releaseStripsDiagnosticLogsAndChecksTheDex() {
        // M5 (pregled 5.1, Murat 5.7, Boby #250): R8 uklanja Log.v/d/i; Log.w i Log.e ostaju.
        val rules = File("proguard-rules.pro").readText()
        val rule = Regex("""-assumenosideeffects\s+class\s+android\.util\.Log\s*\{([^}]*)}""").find(rules)
        assertTrue("nema -assumenosideeffects za android.util.Log", rule != null)
        val methods = Regex("""public\s+static\s+int\s+(\w+)\(\.\.\.\);""").findAll(rule!!.groupValues[1]).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("v", "d", "i"), methods)
        assertFalse("zastareo komentar iz 0.1", rules.contains("dodaju priče koje uvode te biblioteke"))
        // Pravilo se proverava i na stvarnom release APK-u: checkReleaseDexLogging uz assembleRelease i check.
        assertTrue(script.contains("abstract class CheckDexLoggingTask"))
        // N10: parser dex-a je u buildSrc (DexScan, pod DexScanTest); zadatak ga samo zove.
        assertTrue(script.contains("DexScan.diagnosticLogCalls(dex)"))
        assertTrue(File("../buildSrc/src/main/java/rs/agoga/tvfinder/buildcheck/DexScan.java").readText().contains("\"Landroid/util/Log;\""))
        assertTrue(
            Regex("""tasks\.matching\s*\{\s*it\.name\s+in\s+setOf\(\s*"assembleRelease"\s*,\s*"check"\s*\)\s*}\s*\.configureEach\s*\{\s*dependsOn\(\s*dexLogging\s*\)\s*}""")
                .containsMatchIn(script),
        )
    }

    @Test
    fun story02_signingPasswordsAreAssignedOnlyFromProperties() {
        // Review S6: ni literal ni pomoćna promenljiva; samo vrednost pročitana iz Gradle svojstava.
        val assignments = Regex("""\b(storePassword|keyPassword|keyAlias|storeFile)\s*=\s*(.+)""").findAll(script).toList()
        assertEquals(4, assignments.size)
        for (a in assignments) {
            val (name, rhs) = a.destructured
            val expected = if (name == "storeFile") "store" else "signingProps.getValue(\"$name\")"
            assertEquals("$name mora doći iz Gradle svojstava", expected, rhs.trim())
        }
    }
}
