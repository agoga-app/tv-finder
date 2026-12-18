package rs.agoga.tvfinder.data

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import rs.agoga.tvfinder.data.claude.ClaudeClient
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.tmdb.TmdbClient
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyShape
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.port.ClaudeReply
import java.util.concurrent.TimeUnit

/**
 * M1 (pregled 5.1, Boby #250) i KEY-04 (Murat #247, §3 #5): ključ nikad ne izlazi iz adaptera ni u jednoj poruci,
 * `toString`-u ili izuzetku. Lažni ključevi imaju jedinstven rep (§4.6), pa provera podniza duža od 4 znaka ima smisla.
 */
class KeyLeakTest {
    private val server = MockWebServer()

    @Before fun setUp() = server.start()
    @After fun tearDown() = server.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    // ---- M1: oblik ključa ----

    @Test fun key04_keyShapeRejectsForeignCharsInTheMiddle() {
        // Sklopljen u vreme izvršavanja (joinToString), da ni .class fajl testa nema oblik ključa (check-secrets --dir).
        val anthropicOk = listOf("sk-", "ant-", "NOTREAL_", "x.0").joinToString("")
        assertTrue(KeyShape.looksComplete(KeyKind.ANTHROPIC, anthropicOk))
        for (bad in listOf("\n", "\r", " ", "\t", "č", "\u0430" /* ćirilično а */, "\u200B", "\u007F", "\u0000", "+", "/")) {
            val withBad = anthropicOk.substring(0, 12) + bad + anthropicOk.substring(12)
            assertFalse("Anthropic sa ${bad.map { it.code }}", KeyShape.looksComplete(KeyKind.ANTHROPIC, withBad))
            val tmdb = "eyJ" + "a".repeat(60) + bad + "b".repeat(60)
            assertFalse("TMDB sa ${bad.map { it.code }}", KeyShape.looksComplete(KeyKind.TMDB, tmdb))
        }
        assertTrue(KeyShape.looksComplete(KeyKind.TMDB, "eyJ" + "a".repeat(40) + "." + "b".repeat(40) + "_-" + "c".repeat(20)))
        assertFalse(KeyShape.charsetOk(""))
    }

    /** Zašto M1 postoji: OkHttp za loš znak u x-api-key baca izuzetak sa CELOM vrednošću u poruci. */
    @Test fun okHttpWouldLeakTheKeyInItsMessage_soTheClientMustNeverBuildSuchRequest() {
        try {
            Request.Builder().url("http://localhost/").header("x-api-key", BAD_ANTHROPIC).build()
            fail("OkHttp je prihvatio zaglavlje sa prelomom reda")
        } catch (e: IllegalArgumentException) {
            assertTrue("pretpostavka testa: poruka nosi ključ", e.message.orEmpty().contains(UNIQUE_TAIL))
        }
    }

    @Test fun m1_claudeWithForeignCharKeyFailsQuietlyNotSentAndNoLeak() {
        for (bad in listOf(BAD_ANTHROPIC, BAD_ANTHROPIC_CYR)) {
            val keys = FakeKeys(KeyKind.ANTHROPIC to bad)
            val c = ClaudeClient(Http.client(), keys, server.url("/v1/messages").toString(), FixedRegion("RS"))
            val r = try {
                run { c.ask("dark", ClaudeModels.HAIKU) }
            } catch (e: Throwable) {
                fail("ClaudeClient je bacio ${e.javaClass.simpleName}"); return
            }
            r as ClaudeReply.Failed
            assertEquals(AppError.KeyRejected(Backend.ANTHROPIC), r.error)
            assertFalse("zahtev nije poslat: release, ne naplata", r.maybeReachedServer)
            assertEquals(null, r.usage)
            assertTrue(keys.state(KeyKind.ANTHROPIC).value is KeyState.Rejected)
            assertNoLeak(r.toString(), bad)
            assertNoLeak(keys.state(KeyKind.ANTHROPIC).value.toString(), bad, allowLast4 = true)
        }
        assertEquals(0, server.requestCount)
    }

    @Test fun m1_tmdbWithForeignCharTokenFailsQuietlyNotSentAndNoLeak() {
        val keys = FakeKeys(KeyKind.TMDB to BAD_TMDB)
        val c = TmdbClient(Http.client(), keys, server.url("/3/").toString(), FixedRegion("RS"))
        val r = try {
            run { c.searchMulti("dark") }
        } catch (e: Throwable) {
            fail("TmdbClient je bacio ${e.javaClass.simpleName}"); return
        }
        assertEquals(AppResult.Err(AppError.KeyRejected(Backend.TMDB)), r)
        assertTrue(keys.state(KeyKind.TMDB).value is KeyState.Rejected)
        assertNoLeak(r.toString(), BAD_TMDB)
        assertEquals(0, server.requestCount)
    }

    // ---- KEY-04: svaka greška iz tabele, oba klijenta ----

    @Test fun key04_noErrorPathOfEitherClientCarriesTheKey() {
        val httpCases = listOf(401, 403, 429, 500, 529)
        for (code in httpCases) {
            server.enqueue(MockResponse.Builder().code(code).body("""{"type":"error","error":{"message":"x"}}""").build())
            checkClaude("HTTP $code")
            server.enqueue(MockResponse.Builder().code(code).body("""{"status_message":"x"}""").build())
            checkTmdb("HTTP $code")
        }
        server.enqueue(MockResponse.Builder().code(200).body("not json").build())
        checkClaude("loš JSON")
        server.enqueue(MockResponse.Builder().code(200).body("not json").build())
        checkTmdb("loš JSON")

        // Istek: kratak readTimeout na klijentu, server kasni sa telom.
        val slow = Http.client().newBuilder().readTimeout(150, TimeUnit.MILLISECONDS).build()
        server.enqueue(MockResponse.Builder().code(200).body("{}").headersDelay(2, TimeUnit.SECONDS).build())
        checkClaude("istek", slow)
        server.enqueue(MockResponse.Builder().code(200).body("{}").headersDelay(2, TimeUnit.SECONDS).build())
        checkTmdb("istek", slow)

        // Ugašen server.
        val url = server.url("/")
        server.close()
        checkClaude("ugašen server", url = url.resolve("/v1/messages").toString())
        checkTmdb("ugašen server", url = url.resolve("/3/").toString())
    }

    private fun checkClaude(case: String, http: OkHttpClient = Http.client(), url: String = server.url("/v1/messages").toString()) {
        val keys = FakeKeys(KeyKind.ANTHROPIC to GOOD_ANTHROPIC)
        val r = try {
            run { ClaudeClient(http, keys, url, FixedRegion("RS")).ask("dark", ClaudeModels.HAIKU) }
        } catch (e: Throwable) {
            assertNoLeak(e.stackTraceToString(), GOOD_ANTHROPIC); fail("$case: Claude je bacio ${e.javaClass.simpleName}"); return
        }
        assertTrue("$case: $r", r is ClaudeReply.Failed)
        assertNoLeak(r.toString(), GOOD_ANTHROPIC)
        assertNoLeak((r as ClaudeReply.Failed).error.toString(), GOOD_ANTHROPIC)
        assertNoLeak(keys.state(KeyKind.ANTHROPIC).value.toString(), GOOD_ANTHROPIC, allowLast4 = true)
    }

    private fun checkTmdb(case: String, http: OkHttpClient = Http.client(), url: String = server.url("/3/").toString()) {
        val keys = FakeKeys(KeyKind.TMDB to GOOD_TMDB)
        val r = try {
            run { TmdbClient(http, keys, url, FixedRegion("RS")).searchMulti("dark") }
        } catch (e: Throwable) {
            assertNoLeak(e.stackTraceToString(), GOOD_TMDB); fail("$case: TMDB je bacio ${e.javaClass.simpleName}"); return
        }
        assertTrue("$case: $r", r is AppResult.Err)
        assertNoLeak(r.toString(), GOOD_TMDB)
        assertNoLeak(keys.state(KeyKind.TMDB).value.toString(), GOOD_TMDB, allowLast4 = true)
    }

    companion object {
        const val UNIQUE_TAIL = "0000WXYZ"
        const val GOOD_ANTHROPIC = "test-anthropic-key-NOTREAL-0000WXYZ"
        const val GOOD_TMDB = "test-tmdb-token-NOTREAL-0000ABCD"
        const val BAD_ANTHROPIC = "test-anthropic-key-NOTREAL\n-0000WXYZ"
        const val BAD_ANTHROPIC_CYR = "test-anthropic-key-NOTREAL-\u04300000WXYZ"
        const val BAD_TMDB = "test-tmdb-token-NOTREAL\r\n-0000ABCD"

        /** Tekst ne sme da sadrži nijedan podniz ključa duži od 4 znaka (poslednja 4 smeju, AD-1). */
        fun assertNoLeak(text: String, key: String, allowLast4: Boolean = false) {
            val clean = key.filter { KeyShape.allowedChar(it) }
            for (len in 5..clean.length) {
                for (i in 0..clean.length - len) {
                    val part = clean.substring(i, i + len)
                    assertFalse("podniz ključa '$part' u: $text", text.contains(part))
                }
            }
            if (!allowLast4) assertFalse(text.contains(key))
        }
    }
}
