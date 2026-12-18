package rs.agoga.tvfinder.ui

import androidx.compose.ui.focus.FocusRequester
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.ui.focus.guardFocus
import rs.agoga.tvfinder.ui.focus.tryFocus

/**
 * N9 (pregled 5.1): kartica u LazyRow van ekrana nije komponovana, pa njen FocusRequester nije vezan.
 * Zahtev za fokus tada ne sme da obori aplikaciju. (Compose 1.13 na JVM-u za nevezan zahtev ne baca, ali starije
 * verzije i stanja usred rasporeda bacaju IllegalStateException; zato zaštita i test na samoj zaštiti.)
 */
class FocusHostTryFocusTest {

    @Test
    fun n9_unattachedRequesterDoesNotThrow() {
        val requester = FocusRequester()
        requester.tryFocus()
        requester.tryFocus()
    }

    @Test
    fun n9_guardSwallowsIllegalStateOnly() {
        var calls = 0
        guardFocus {
            calls++
            throw IllegalStateException("FocusRequester is not initialized")
        }
        assertEquals(1, calls)
        val other = runCatching { guardFocus { throw IllegalArgumentException("druga greška") } }.exceptionOrNull()
        assertTrue("druga greška fokusa ne sme da nestane bez traga", other is IllegalArgumentException)
    }

    @Test
    fun n9_tryFocusGoesThroughTheGuard() {
        // G9: golo requestFocus() u tryFocus (bez guardFocus) obara ovaj test.
        val code = File("src/main/java/rs/agoga/tvfinder/ui/focus/FocusHost.kt").readText()
        val tryFocus = code.substringAfter("internal fun FocusRequester.tryFocus()").substringBefore("\n}")
        assertTrue(tryFocus.contains("guardFocus { requestFocus() }"))
        val guard = code.substringAfter("internal inline fun guardFocus").substringBefore("\n}")
        assertTrue(guard.contains("catch (_: IllegalStateException)"))
        assertFalse(guard.contains("runCatching"))
        assertFalse(guard.contains("Throwable"))
        assertTrue("u ui/ se fokus traži samo kroz tryFocus", File("src/main/java/rs/agoga/tvfinder/ui").walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "FocusHost.kt" }
            .none { Regex("""\.requestFocus\(\)""").containsMatchIn(it.readText()) })
    }
}
