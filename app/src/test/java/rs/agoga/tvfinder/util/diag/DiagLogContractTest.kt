package rs.agoga.tvfinder.util.diag

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Priča 5.7, statički deo (test-plan §12.2 t. 6): obara build ako se dijagnostički log pojavi van [DiagLog]-a.
 * - `Log.v`, `Log.d`, `Log.i` i `Log.wtf` postoje samo u DiagLog.kt (iza zastavice).
 * - Dijagnostički tag (`"TVF-…"`) postoji samo u DiagLog.kt, pa ga ni `Log.w`/`Log.e` ne mogu koristiti drugde.
 * - Nema `println`/`System.out`/`printStackTrace` u aplikaciji (zaobilazni put do logcat-a).
 * Release i dalje čuva checkReleaseDexLogging (Log.v/d/i u dex-u APK-a); ovaj test to ne ponavlja.
 */
class DiagLogContractTest {
    private val root = File("src/main/java")
    private val helper = "DiagLog.kt"

    private fun sources(): Map<String, String> =
        root.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "java") }
            .associate { it.relativeTo(root).invariantSeparatorsPath to it.readText() }

    /** Kod bez komentara (redovi koji počinju sa dve kose crte, zvezdicom ili otvaranjem komentara). */
    private fun code(text: String): String = text.lines().filterNot {
        val t = it.trim()
        t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")

    @Test fun story57_verboseDebugInfoLogOnlyInDiagLog() {
        val call = Regex("""\bLog\.(v|d|i|wtf)\s*\(""")
        val outside = sources().filterKeys { !it.endsWith("/$helper") }
            .flatMap { (name, text) -> call.findAll(code(text)).map { "$name: ${it.value}" }.toList() }
        assertEquals("Log.v/d/i/wtf van DiagLog-a (priča 5.7)", emptyList<String>(), outside)
        assertTrue("DiagLog je jedini koji piše dijagnostiku", call.containsMatchIn(sources().entries.single { it.key.endsWith("/$helper") }.value))
    }

    @Test fun story57_diagnosticTagOnlyInDiagLog() {
        val tag = Regex(""""TVF-""")
        val outside = sources().filterKeys { !it.endsWith("/$helper") }.filterValues { tag.containsMatchIn(code(it)) }.keys
        assertEquals("dijagnostički tag van DiagLog-a (priča 5.7)", emptySet<String>(), outside)
    }

    @Test fun story57_noOtherPathToLogcat() {
        val other = Regex("""\bprintln\s*\(|System\.(out|err)\b|\.printStackTrace\s*\(|HttpLoggingInterceptor""")
        val hits = sources().filterValues { other.containsMatchIn(code(it)) }.keys
        assertEquals(emptySet<String>(), hits)
    }

    @Test fun story57_selfTest_detectorsCatchAViolation() {
        // Provera samog detektora: primer kršenja mora biti nađen (inače bi test prolazio uvek).
        val bad = "fun f() {\n    Log.i(\"TVF-PLAN\", \"plan\")\n}"
        assertTrue(Regex("""\bLog\.(v|d|i|wtf)\s*\(""").containsMatchIn(code(bad)))
        assertTrue(Regex(""""TVF-""").containsMatchIn(code(bad)))
    }
}
