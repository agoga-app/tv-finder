package rs.agoga.tvfinder.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import rs.agoga.tvfinder.data.claude.ClaudeClient
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.tmdb.TmdbClient
import rs.agoga.tvfinder.domain.FakeLedger
import rs.agoga.tvfinder.domain.FakeSettings
import rs.agoga.tvfinder.domain.MutableClock
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.ClaudeUsage
import rs.agoga.tvfinder.domain.model.KeyCheckResult
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.port.ClaudePingPort
import rs.agoga.tvfinder.domain.port.ClaudeReply
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.usecase.GuardedClaude
import rs.agoga.tvfinder.domain.usecase.SpendGuard
import rs.agoga.tvfinder.ui.keys.KeyCheckUi
import rs.agoga.tvfinder.ui.keys.KeysViewModel
import rs.agoga.tvfinder.ui.keys.keepsRemoveConfirm
import rs.agoga.tvfinder.ui.keys.removeKey
import java.time.Instant
import java.time.YearMonth

/**
 * 5.6 (priče 1.2, 2.1, 2.3): „Check“ i „Remove“ na ekranu Keys. Samo MockWebServer i lažni portovi;
 * nikad pravi TMDB ni Anthropic. Lažni ključevi su očigledno lažni (NOTREAL).
 */
class Story56KeyCheckTest {
    private val server = MockWebServer()
    private val dec = YearMonth.of(2026, 12)
    private val clock = MutableClock(Instant.parse("2026-12-18T20:00:00Z"))
    private val settings = FakeSettings()
    private val ledger = FakeLedger()
    private val guard = SpendGuard(settings, ledger, clock)

    @Before fun setUp() = server.start()
    @After fun tearDown() = server.close()

    private fun respond(code: Int, body: String) = server.enqueue(MockResponse.Builder().code(code).body(body).build())
    private fun <T> run(block: suspend () -> T): T = runBlocking { withTimeout(5_000) { block() } }
    private fun booked() = ledger.months[dec] ?: 0L

    // ---- TMDB: GET /3/configuration ----

    private fun tmdb(keys: FakeKeys) = TmdbClient(Http.client(), keys, server.url("/3/").toString(), FixedRegion("RS"))

    @Test fun tmdbCheckCallsConfigurationWithBearer() {
        respond(200, """{"images":{"base_url":"x"},"change_keys":[]}""")
        val r = run { tmdb(FakeKeys(KeyKind.TMDB to "test-token-NOTREAL")).checkKey() }
        assertEquals(KeyCheckResult.OK, KeyCheckResult.from(r))
        val req = server.takeRequest()
        assertEquals("/3/configuration", req.url.encodedPath)
        assertEquals("GET", req.method)
        assertEquals("Bearer test-token-NOTREAL", req.headers["Authorization"])
    }

    @Test fun tmdbCheckRejectedMarksKeyRejected() {
        respond(401, """{"status_code":7}""")
        val keys = FakeKeys(KeyKind.TMDB to "test-token-NOTREAL")
        assertEquals(KeyCheckResult.REJECTED, KeyCheckResult.from(run { tmdb(keys).checkKey() }))
        assertTrue(keys.state(KeyKind.TMDB).value is KeyState.Rejected)
    }

    @Test fun tmdbCheckServerErrorAndNetworkErrorAndMissingKey() {
        respond(503, "")
        assertEquals(KeyCheckResult.SERVICE, KeyCheckResult.from(run { tmdb(FakeKeys(KeyKind.TMDB to "test-token-NOTREAL")).checkKey() }))
        assertEquals(KeyCheckResult.NOT_SET, KeyCheckResult.from(run { tmdb(FakeKeys()).checkKey() }))
        assertEquals(1, server.requestCount)
        val url = server.url("/3/")
        server.close()
        val down = TmdbClient(Http.client(), FakeKeys(KeyKind.TMDB to "test-token-NOTREAL"), url.toString(), FixedRegion("RS"))
        assertEquals(KeyCheckResult.NETWORK, KeyCheckResult.from(run { down.checkKey() }))
    }

    // ---- Claude: najmanji zahtev, samo kroz SpendGuard ----

    private fun claude(keys: FakeKeys = FakeKeys(KeyKind.ANTHROPIC to "test-anthropic-key-NOTREAL")) =
        ClaudeClient(Http.client(), keys, server.url("/v1/messages").toString(), FixedRegion("RS"))

    private val pingOk = """{"id":"msg_1","type":"message","role":"assistant","model":"claude-haiku-5-5",
        "stop_reason":"max_tokens","content":[{"type":"thinking","thinking":""}],"usage":{"input_tokens":8,"output_tokens":16}}"""

    @Test fun claudePingIsMinimalAndGoesThroughSpendGuard() {
        respond(200, pingOk)
        val c = claude()
        val r = run { GuardedClaude(c, guard, settings).checkKey(c) }
        assertEquals(AppResult.Ok(Unit), r)
        val req = server.takeRequest()
        assertEquals("test-anthropic-key-NOTREAL", req.headers["x-api-key"])
        val body = Http.json.parseToJsonElement(req.body!!.utf8()).jsonObject
        assertEquals(ClaudeModels.HAIKU, body["model"]!!.jsonPrimitive.content)
        assertEquals(ClaudeClient.PING_MAX_TOKENS, body["max_tokens"]!!.jsonPrimitive.int)
        assertNull("bez sistemskog prompta", body["system"])
        assertEquals(1, body["messages"]!!.jsonArray.size)
        assertNull("bez šeme odgovora", body["output_config"]!!.jsonObject["format"])
        // Knjiženo po stvarnoj potrošnji (8 ulaznih + 16 izlaznih tokena Haiku-a), rezervacija zatvorena.
        assertEquals(SpendGuard.cost(settings.prices.getValue(ClaudeModels.HAIKU), 8, 16), booked())
        assertEquals(0L, guard.status.value.reservedMicros)
    }

    @Test fun claudeCheckBlockedWhenLimitOffOrReachedSendsNothing() {
        val c = claude()
        settings.limit.value = SpendLimit.Off
        assertEquals(KeyCheckResult.LIMIT_OFF, KeyCheckResult.from(run { GuardedClaude(c, guard, settings).checkKey(c) }))
        settings.limit.value = SpendLimit.Usd(1_000_000)
        ledger.months[dec] = 1_000_000
        assertEquals(KeyCheckResult.LIMIT_REACHED, KeyCheckResult.from(run { GuardedClaude(c, guard, settings).checkKey(c) }))
        assertEquals("ništa nije poslato", 0, server.requestCount)
        assertEquals(1_000_000L, booked())
    }

    @Test fun claudeCheckRejectedAndMissingKey() {
        respond(401, """{"type":"error","error":{"type":"authentication_error"}}""")
        val keys = FakeKeys(KeyKind.ANTHROPIC to "test-anthropic-key-NOTREAL")
        val c = claude(keys)
        assertEquals(KeyCheckResult.REJECTED, KeyCheckResult.from(run { GuardedClaude(c, guard, settings).checkKey(c) }))
        assertTrue(keys.state(KeyKind.ANTHROPIC).value is KeyState.Rejected)
        val missing = claude(FakeKeys())
        val before = booked()
        assertEquals(KeyCheckResult.NOT_SET, KeyCheckResult.from(run { GuardedClaude(missing, guard, settings).checkKey(missing) }))
        assertEquals("neposlat zahtev se ne naplaćuje (release)", before, booked())
        assertEquals(1, server.requestCount)
        assertEquals(0L, guard.status.value.reservedMicros)
    }

    @Test fun pingWithoutUsageIsBadResponseAndBooksFullReservation() {
        respond(200, """{"type":"message"}""")
        val c = claude()
        assertEquals(KeyCheckResult.SERVICE, KeyCheckResult.from(run { GuardedClaude(c, guard, settings).checkKey(c) }))
        assertEquals(guard.reservationMicros(ClaudeModels.HAIKU), booked())
    }

    @Test fun checkNeverUsesTheSearchPort() {
        val search = object : RecommendationPort {
            override suspend fun ask(query: String, model: String): ClaudeReply = error("pretraga se ne zove pri proveri")
        }
        val ping = object : ClaudePingPort {
            override suspend fun ping(model: String): ClaudeReply = ClaudeReply.Answered(ClaudeClient.PING_OK, ClaudeUsage(model, 8, 1))
        }
        assertEquals(AppResult.Ok(Unit), run { GuardedClaude(search, guard, settings).checkKey(ping) })
    }

    // ---- KeysViewModel: Check i Remove ----

    private val now = CoroutineScope(Dispatchers.Unconfined)

    @Test fun viewModelCheckShowsCheckingThenResultAndIgnoresSecondPress() {
        val gate = CompletableDeferred<AppResult<Unit>>()
        var calls = 0
        val vm = KeysViewModel(FakeKeys(KeyKind.TMDB to "test-token-NOTREAL"), now, checkTmdb = { calls++; gate.await() })
        vm.check(KeyKind.TMDB)
        assertEquals(KeyCheckUi.Checking, vm.state.value.checks[KeyKind.TMDB])
        vm.check(KeyKind.TMDB)
        assertEquals(1, calls)
        gate.complete(AppResult.Err(AppError.KeyRejected(Backend.TMDB)))
        assertEquals(KeyCheckUi.Done(KeyCheckResult.REJECTED), vm.state.value.checks[KeyKind.TMDB])
        // Nov unos briše stari ishod.
        vm.onInput(KeyKind.TMDB, "x")
        assertNull(vm.state.value.checks[KeyKind.TMDB])
        // Bez provere (null) dugme ne radi ništa.
        vm.check(KeyKind.ANTHROPIC)
        assertNull(vm.state.value.checks[KeyKind.ANTHROPIC])
    }

    @Test fun viewModelCheckThatThrowsShowsServiceAndNeverTheMessage() {
        val secret = KeyLeakTest.GOOD_ANTHROPIC
        val vm = KeysViewModel(FakeKeys(), now, checkClaude = { throw IllegalArgumentException(secret) })
        vm.check(KeyKind.ANTHROPIC)
        assertEquals(KeyCheckUi.Done(KeyCheckResult.SERVICE), vm.state.value.checks[KeyKind.ANTHROPIC])
        KeyLeakTest.assertNoLeak(vm.state.value.toString(), secret)
    }

    private fun removingKeys(): Pair<FakeKeys, rs.agoga.tvfinder.domain.port.KeyStorePort> {
        val keys = FakeKeys(KeyKind.TMDB to "test-token-NOTREAL", KeyKind.ANTHROPIC to "test-anthropic-key-NOTREAL")
        val removing = object : rs.agoga.tvfinder.domain.port.KeyStorePort by keys {
            override suspend fun remove(kind: KeyKind) {
                keys.remove(kind)
                keys.states.getValue(kind).value = KeyState.Missing
            }
        }
        return keys to removing
    }

    @Test fun viewModelRemoveNeedsConfirmAndShowsNotSet() = runTest {
        val (keys, removing) = removingKeys()
        val vm = KeysViewModel(removing, backgroundScope)
        runCurrent()
        vm.remove(KeyKind.TMDB)
        assertEquals("prvi OK samo traži potvrdu", KeyKind.TMDB, vm.state.value.confirmRemove)
        assertTrue(keys.read(KeyKind.TMDB) != null)
        vm.cancelRemove()
        assertNull(vm.state.value.confirmRemove)
        vm.remove(KeyKind.TMDB)
        vm.remove(KeyKind.TMDB)
        runCurrent()
        assertNull(keys.read(KeyKind.TMDB))
        assertEquals(KeyState.Missing, vm.state.value.status[KeyKind.TMDB])
        assertNull(vm.state.value.confirmRemove)
        assertFalse("drugi ključ ostaje", keys.read(KeyKind.ANTHROPIC) == null)
        // Potvrda za jedan ključ ne briše drugi.
        vm.remove(KeyKind.TMDB)
        vm.remove(KeyKind.ANTHROPIC)
        assertEquals(KeyKind.ANTHROPIC, vm.state.value.confirmRemove)
        runCurrent()
        assertTrue(keys.read(KeyKind.ANTHROPIC) != null)
    }

    /** Recenzent M1: potvrda ističe posle 3 s; kasniji OK samo ponovo naoruža. */
    @Test fun removeConfirmExpiresAfterThreeSeconds() = runTest {
        val (keys, removing) = removingKeys()
        val vm = KeysViewModel(removing, backgroundScope)
        vm.remove(KeyKind.TMDB)
        advanceTimeBy(KeysViewModel.CONFIRM_MS - 1)
        assertEquals(KeyKind.TMDB, vm.state.value.confirmRemove)
        advanceTimeBy(2)
        assertNull("istekla", vm.state.value.confirmRemove)
        vm.remove(KeyKind.TMDB)
        runCurrent()
        assertEquals("posle isteka drugi OK samo naoruža", KeyKind.TMDB, vm.state.value.confirmRemove)
        assertTrue(keys.read(KeyKind.TMDB) != null)
        // Ponovno naoružavanje daje punih 3 s (stari tajmer ne briše novu potvrdu).
        advanceTimeBy(KeysViewModel.CONFIRM_MS - 1)
        vm.remove(KeyKind.TMDB)
        runCurrent()
        assertNull(keys.read(KeyKind.TMDB))
    }

    /** Recenzent M1: fokus na Remove drugog ključa i nazad ne briše. */
    @Test fun focusOnOtherRemoveAndBackDoesNotDelete() = runTest {
        val (keys, removing) = removingKeys()
        val vm = KeysViewModel(removing, backgroundScope)
        vm.remove(KeyKind.TMDB)
        assertTrue(keepsRemoveConfirm(removeKey(KeyKind.TMDB), vm.state.value.confirmRemove))
        // Fokus ide na Remove Anthropic ključa: ekran poništava potvrdu.
        assertFalse(keepsRemoveConfirm(removeKey(KeyKind.ANTHROPIC), vm.state.value.confirmRemove))
        vm.cancelRemove()
        // Nazad na Remove TMDB: nije naoružano, OK samo traži potvrdu.
        assertFalse(keepsRemoveConfirm(removeKey(KeyKind.TMDB), vm.state.value.confirmRemove))
        vm.remove(KeyKind.TMDB)
        runCurrent()
        assertEquals(KeyKind.TMDB, vm.state.value.confirmRemove)
        assertTrue(keys.read(KeyKind.TMDB) != null)
        assertTrue(keys.read(KeyKind.ANTHROPIC) != null)
        assertFalse(keepsRemoveConfirm("tmdb", KeyKind.TMDB))
        assertFalse(keepsRemoveConfirm(removeKey(KeyKind.TMDB), null))
    }

    /** Recenzent N2: uspešan Check skida Rejected sa tog ključa. */
    @Test fun successfulCheckClearsRejected() = runTest {
        val keys = FakeKeys(KeyKind.TMDB to "test-token-NOTREAL", KeyKind.ANTHROPIC to "test-anthropic-key-NOTREAL")
        keys.markRejected(KeyKind.TMDB)
        keys.markRejected(KeyKind.ANTHROPIC)
        val vm = KeysViewModel(keys, backgroundScope, checkTmdb = { AppResult.Ok(Unit) }, checkClaude = { AppResult.Err(AppError.NoNetwork) })
        vm.check(KeyKind.TMDB)
        vm.check(KeyKind.ANTHROPIC)
        runCurrent()
        assertEquals(KeyState.Saved("REAL"), keys.state(KeyKind.TMDB).value)
        assertEquals(KeyState.Saved("REAL"), vm.state.value.status[KeyKind.TMDB])
        assertTrue("neuspela provera ne skida Rejected", keys.state(KeyKind.ANTHROPIC).value is KeyState.Rejected)
    }
}
