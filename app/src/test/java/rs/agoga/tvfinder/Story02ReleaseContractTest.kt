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
    fun story02_releaseManifestCheckRunsWithAssembleAndCheck() {
        assertTrue(script.contains("SingleArtifact.MERGED_MANIFEST"))
        assertTrue(Regex("""DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION""").containsMatchIn(script))
        assertTrue(script.contains("\"assembleRelease\""))
    }
}
