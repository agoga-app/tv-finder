package rs.agoga.tvfinder.util.diag

import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Priča 5.7 (test-plan §12.2): jedna zastavica za dijagnostiku, isključena po default-u, u release buildu
 * nemoguća za uključivanje; jedan tag po temi; ključ, zaglavlje i QR token ne idu u log.
 */
class DiagLogTest {
    private val lines = mutableListOf<Pair<String, String>>()
    private val original = DiagLog.sink

    init {
        DiagLog.sink = { tag, msg -> lines += tag to msg }
    }

    @After fun tearDown() {
        DiagLog.setEnabled(false)
        DiagLog.sink = original
    }

    @Test fun story57_gate_offByDefault_andReleaseCannotEnable() {
        val release = DiagGate(debugBuild = false)
        assertFalse(release.enabled)
        release.setEnabled(true)
        assertFalse("release build ne sme da uključi dijagnostiku", release.enabled)
        assertFalse(release.available)

        val debug = DiagGate(debugBuild = true)
        assertFalse("i u debug buildu je podrazumevano isključena", debug.enabled)
        debug.setEnabled(true)
        assertTrue(debug.enabled)
        debug.setEnabled(false)
        assertFalse(debug.enabled)
    }

    @Test fun story57_availabilityComesOnlyFromBuildConfigDebug() {
        val src = File("src/main/java/rs/agoga/tvfinder/util/diag/DiagLog.kt").readText()
        assertTrue(src.contains("DiagGate(debugBuild = BuildConfig.DEBUG)"))
        // JVM testovi se puštaju nad debug varijantom.
        assertEquals(rs.agoga.tvfinder.BuildConfig.DEBUG, DiagLog.available)
        assertFalse("zastavica se ne pamti između pokretanja", Regex("SharedPreferences|DataStore|getSharedPreferences").containsMatchIn(src))
    }

    @Test fun story57_offMeansNothingLogged_andMessageNotEvenBuilt() {
        var built = false
        DiagLog.log(DiagLog.Topic.NET) { built = true; "x" }
        assertFalse(built)
        assertTrue(lines.isEmpty())
    }

    @Test fun story57_onLogsWithOneTagPerTopic() {
        DiagLog.setEnabled(true)
        DiagLog.log(DiagLog.Topic.SELF) { "tmdb=Ok wikidata=Http(code=403)" }
        assertEquals(listOf("TVF-SELF" to "tmdb=Ok wikidata=Http(code=403)"), lines)
        val tags = DiagLog.Topic.entries.map { it.tag }
        assertEquals("tagovi su jedinstveni", tags.size, tags.toSet().size)
        assertTrue(tags.all { it.startsWith("TVF-") && it.length <= 23 })
    }

    @Test fun story57_scrubHidesKeysHeadersAndQrToken() {
        // Lažni ključevi se sklapaju iz delova, da izvorni kod ne liči na ključ (tools/check-secrets.py).
        val anthropic = "sk" + "-ant-" + "api03-NOTREAL" + "a".repeat(30)
        val jwt = "ey" + "J" + "h".repeat(30) + "." + "ey" + "J" + "p".repeat(30) + "." + "s".repeat(30)
        val qr = "0123456789abcdef0123456789abcdef"
        val dirty = "x-api-key: $anthropic Authorization=Bearer $jwt url http://192.168.1.2:4000/t/$qr token $jwt"
        val clean = DiagLog.scrub(dirty)
        for (secret in listOf(anthropic, jwt, qr, anthropic.takeLast(20), jwt.take(20))) {
            assertFalse("procurelo: $clean", clean.contains(secret))
        }
        assertTrue(clean.contains("[skriveno]"))
    }

    @Test fun n9_shortSecretAfterHeaderOrBearerIsHidden() {
        val clean = DiagLog.scrub("Authorization: Bearer abc123 x-api-key=k9z")
        assertFalse(clean, clean.contains("abc123"))
        assertFalse(clean, clean.contains("k9z"))
    }

    @Test fun story57_scrubKeepsWhatSection12_2Allows() {
        val ok = "wikidata Q79784 P1874: HTTP 403, ID 70153404, 312 ms, max show/9f9c1f43-61b8-4a43-9a65-ec0c4c8b2b5a"
        assertEquals(ok, DiagLog.scrub(ok))
        val long = "a ".repeat(400)
        assertTrue(DiagLog.scrub(long).length <= DiagLog.MAX_LENGTH + 1)
    }
}
