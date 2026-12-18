package rs.agoga.tvfinder.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import rs.agoga.tvfinder.data.FakeKeys
import rs.agoga.tvfinder.data.FixedRegion
import rs.agoga.tvfinder.data.KeyLeakTest
import rs.agoga.tvfinder.data.claude.ClaudeClient
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.model.ClaudeIntent
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.ClaudeUsage
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Query
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.ClaudeReply
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.port.TmdbPort
import rs.agoga.tvfinder.domain.usecase.GuardedClaude
import rs.agoga.tvfinder.domain.usecase.QueryRouter
import rs.agoga.tvfinder.domain.usecase.SpendGuard
import java.time.Instant
import java.time.YearMonth

/**
 * M2 (pregled 5.1, Boby #250): GuardedClaude je jedino mesto koje bira settle / settleFull / release (W1).
 * Svaka grana se proverava kroz knjigu, ne kroz unutrašnjost. Uz to CL-08 i CL-13 (Murat #247).
 */
class GuardedClaudeTest {
    private val dec = YearMonth.of(2026, 12)
    private val clock = MutableClock(Instant.parse("2026-12-17T20:00:00Z"))
    private val settings = FakeSettings()
    private val ledger = FakeLedger()
    private val guard = SpendGuard(settings, ledger, clock)
    private val full = 1_324L // rezervacija za Haiku (AD-4)
    private val usage = ClaudeUsage(ClaudeModels.HAIKU, 1500, 400) // 350 µUSD

    private class Port(val reply: suspend () -> ClaudeReply) : RecommendationPort {
        var calls = 0
        override suspend fun ask(query: String, model: String): ClaudeReply {
            calls++
            return reply()
        }
    }

    private fun booked() = ledger.months[dec] ?: 0L

    private fun assertNothingReserved() = assertEquals(0L, guard.status.value.reservedMicros)

    @Test fun answeredSettlesActualUsage() = runTest {
        val port = Port { ClaudeReply.Answered(ClaudeAnswer(ClaudeIntent.UNCLEAR, emptyList(), emptyList()), usage) }
        assertTrue(GuardedClaude(port, guard, settings).ask("dark") is AppResult.Ok)
        assertEquals(350L, booked())
        assertNothingReserved()
    }

    @Test fun failedWithUsageSettlesActualUsage() = runTest {
        val port = Port { ClaudeReply.Failed(AppError.BadResponse(Backend.ANTHROPIC), usage, maybeReachedServer = true) }
        assertEquals(AppResult.Err(AppError.BadResponse(Backend.ANTHROPIC)), GuardedClaude(port, guard, settings).ask("dark"))
        assertEquals(350L, booked())
        assertNothingReserved()
    }

    /** W1: nepoznat ishod (istek, 5xx bez tela, prekid) = cela rezervacija. Ovo je hvatač ubačene greške G2. */
    @Test fun failedThatMayHaveReachedServerBooksFullReservation() = runTest {
        for (error in listOf(AppError.Timeout(Backend.ANTHROPIC), AppError.ServiceDown(Backend.ANTHROPIC), AppError.NoNetwork)) {
            val before = booked()
            val port = Port { ClaudeReply.Failed(error, null, maybeReachedServer = true) }
            assertEquals(AppResult.Err(error), GuardedClaude(port, guard, settings).ask("dark"))
            assertEquals("$error", before + full, booked())
            assertNothingReserved()
        }
    }

    @Test fun failedNeverSentBooksNothing() = runTest {
        val port = Port { ClaudeReply.Failed(AppError.NoNetwork, null, maybeReachedServer = false) }
        assertEquals(AppResult.Err(AppError.NoNetwork), GuardedClaude(port, guard, settings).ask("dark"))
        assertEquals(0L, booked())
        assertNothingReserved()
    }

    /** Nepoznat ishod i kad adapter baci (ne bi smeo, AD-10): cela rezervacija, izuzetak ide dalje. */
    @Test fun portThatThrowsBooksFullReservation() = runTest {
        val port = Port { throw IllegalStateException("adapter") }
        try {
            GuardedClaude(port, guard, settings).ask("dark")
            fail("izuzetak mora dalje")
        } catch (_: IllegalStateException) {
        }
        assertEquals(full, booked())
        assertNothingReserved()
    }

    /** Otkazivanje i rok iz QueryRouter-a (12 s, virtuelno vreme): cela rezervacija. */
    @Test fun cancelledByRouterDeadlineBooksFullReservation() = runTest {
        val port = Port { delay(60_000); error("ne stiže") }
        val claude = GuardedClaude(port, guard, settings)
        assertNull(withTimeoutOrNull(QueryRouter.CLAUDE_DEADLINE_MS) { claude.ask("dark") })
        assertEquals(QueryRouter.CLAUDE_DEADLINE_MS, currentTime)
        assertEquals(full, booked())
        assertNothingReserved()

        // Isto kroz pravi QueryRouter: Claude Timeout, TMDB naslovi ostaju, knjiga = još jedna rezervacija.
        val last = QueryRouter(Tmdb(), { q: String -> claude.ask(q) }).run(Query(1, "dark")).toList().last()
        assertEquals(ClaudeStatus.Unavailable(AppError.Timeout(Backend.ANTHROPIC)), last.claude)
        assertEquals(2 * full, booked())
    }

    /** M1: ključ sa nedozvoljenim znakom -> zahtev se ne pravi i ne šalje -> release, bez troška. */
    @Test fun m1_keyWithForeignCharIsReleasedNotCharged() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val client = ClaudeClient(Http.client(), FakeKeys(KeyKind.ANTHROPIC to KeyLeakTest.BAD_ANTHROPIC), server.url("/v1/messages").toString(), FixedRegion("RS"))
            val r = withTimeout(10_000) { GuardedClaude(client, guard, settings).ask("dark") }
            assertEquals(AppResult.Err(AppError.KeyRejected(Backend.ANTHROPIC)), r)
            assertEquals(0L, booked())
            assertNothingReserved()
            assertEquals(0, server.requestCount)
        }
    }

    /** CL-08 (Murat #247, §3 #1): 200 sa stop_reason max_tokens -> BadResponse sa usage, knjiži se usage (settle). */
    @Test fun cl08_maxTokensIsBadResponseAndSettlesUsage() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse.Builder().code(200).body(
                    """{"id":"m","type":"message","role":"assistant","model":"claude-haiku-5-5","stop_reason":"max_tokens",
                    "content":[{"type":"text","text":"{\"intent\":"}],"usage":{"input_tokens":1500,"output_tokens":400}}""",
                ).build(),
            )
            server.start()
            val client = ClaudeClient(Http.client(), FakeKeys(KeyKind.ANTHROPIC to KeyLeakTest.GOOD_ANTHROPIC), server.url("/v1/messages").toString(), FixedRegion("RS"))
            val reply = withTimeout(10_000) { client.ask("dark", ClaudeModels.HAIKU) } as ClaudeReply.Failed
            assertEquals(AppError.BadResponse(Backend.ANTHROPIC), reply.error)
            assertEquals(1500L, reply.usage!!.inputTokens)
            assertEquals(400L, reply.usage!!.outputTokens)
            assertTrue(reply.maybeReachedServer)

            server.enqueue(MockResponse.Builder().code(200).body(
                """{"model":"claude-haiku-5-5","stop_reason":"max_tokens","content":[],"usage":{"input_tokens":1500,"output_tokens":400}}""",
            ).build())
            val r = withTimeout(10_000) { GuardedClaude(client, guard, settings).ask("dark") }
            assertEquals(AppResult.Err(AppError.BadResponse(Backend.ANTHROPIC)), r)
            assertEquals("settle(usage), ne settleFull", 350L, booked())
        }
    }

    /** CL-13 (zatvara i QR-06): SpendGuard odbije -> port se ne zove, knjiga prazna, ništa rezervisano. */
    @Test fun cl13_deniedReservationNeverCallsThePort() = runTest {
        val port = Port { error("ne sme da se zove") }
        settings.setLimit(SpendLimit.Off)
        assertEquals(AppResult.Err(AppError.LimitOff), GuardedClaude(port, guard, settings).ask("dark"))
        assertEquals(0, port.calls)
        assertNull(ledger.months[dec])
        assertNothingReserved()

        settings.setLimit(SpendLimit.DEFAULT)
        ledger.months[dec] = (SpendLimit.DEFAULT as SpendLimit.Usd).usdMicros - (full - 1)
        assertEquals(AppResult.Err(AppError.SpendLimitReached), GuardedClaude(port, guard, settings).ask("dark"))
        assertEquals(0, port.calls)
        assertEquals((SpendLimit.DEFAULT as SpendLimit.Usd).usdMicros - (full - 1), ledger.months[dec])
        assertNothingReserved()

        // (c) QueryRouter sa pravim GuardedClaude: TMDB naslovi stižu, Claude = Unavailable(LimitOff).
        settings.setLimit(SpendLimit.Off)
        val tmdb = Tmdb()
        val claude = GuardedClaude(port, guard, settings)
        val last = QueryRouter(tmdb, { q: String -> claude.ask(q) }).run(Query(3, "dark")).toList().last()
        assertEquals(listOf(Tmdb.DARK), last.titles)
        assertEquals(ClaudeStatus.Unavailable(AppError.LimitOff), last.claude)
        assertEquals(0, port.calls)
        assertFalse(last.titles.isEmpty())
    }

    private class Tmdb : TmdbPort {
        override suspend fun searchMulti(query: String): AppResult<List<TitleCard>> = AppResult.Ok(listOf(DARK))
        override suspend fun search(query: String, mediaType: MediaType?, year: Int?): AppResult<List<TitleCard>> = AppResult.Ok(emptyList())
        override suspend fun details(ref: TitleRef): AppResult<TitleDetails> = error("nije potrebno")
        override suspend fun watchProviders(ref: TitleRef): AppResult<Availability> = error("nije potrebno")

        companion object {
            val DARK = TitleCard(TitleRef(MediaType.TV, 1), "Dark", "Dark", 2017, "", "/p1.jpg")
        }
    }
}
