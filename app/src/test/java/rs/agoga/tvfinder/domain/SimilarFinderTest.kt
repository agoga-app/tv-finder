package rs.agoga.tvfinder.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.data.FakeKeys
import rs.agoga.tvfinder.data.FixedRegion
import rs.agoga.tvfinder.data.KeyLeakTest
import rs.agoga.tvfinder.data.claude.ClaudeClient
import rs.agoga.tvfinder.data.claude.ClaudePrompt
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.model.ClaudeIntent
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.ClaudeRecommendation
import rs.agoga.tvfinder.domain.model.ClaudeUsage
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.ClaudeReply
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.port.SimilarPort
import rs.agoga.tvfinder.domain.port.TmdbPort
import rs.agoga.tvfinder.domain.usecase.GuardedClaude
import rs.agoga.tvfinder.domain.usecase.SimilarFinder
import rs.agoga.tvfinder.domain.usecase.SpendGuard
import java.time.Instant
import java.time.YearMonth

/** Priča 2.8 „Slično i dostupno“: filter dostupnosti, original, najviše 8, SpendGuard, prazno, greška, rok. Bez mreže. */
class SimilarFinderTest {
    private fun card(id: Int, title: String, type: MediaType = MediaType.MOVIE, year: Int = 2010) =
        TitleCard(TitleRef(type, id), title, title, year, "o", null)

    private val original = card(1, "Original")
    private val netflix = Provider(8, "Netflix", null)
    private val max = Provider(1899, "Max", null)
    private val other = Provider(999, "Some local service", null)

    private fun rec(title: String, type: MediaType = MediaType.MOVIE, year: Int? = 2010) =
        ClaudeRecommendation(title, title, year, type, "Because it is similar.")

    private fun answer(vararg recs: ClaudeRecommendation) = ClaudeAnswer(ClaudeIntent.RECOMMEND, emptyList(), recs.toList())

    /** TMDB: naslov po imenu; watch/providers iz mape (nema unosa = greška). Broji pozive. */
    private class Tmdb(val cards: List<TitleCard>, val avail: Map<TitleRef, Availability>) : TmdbPort {
        var searches = 0
        var providerCalls = 0
        override suspend fun searchMulti(query: String): AppResult<List<TitleCard>> = error("nije potrebno")
        override suspend fun search(query: String, mediaType: MediaType?, year: Int?): AppResult<List<TitleCard>> {
            searches++
            return AppResult.Ok(cards.filter { it.title.equals(query, ignoreCase = true) })
        }
        override suspend fun details(ref: TitleRef): AppResult<TitleDetails> = error("nije potrebno")
        override suspend fun watchProviders(ref: TitleRef): AppResult<Availability> {
            providerCalls++
            return avail[ref]?.let { AppResult.Ok(it) } ?: AppResult.Err(AppError.ServiceDown(Backend.TMDB))
        }
    }

    private fun flat(vararg p: Provider) = Availability(p.toList(), emptyList(), emptyList())

    @Test fun keepsOnlyFlatrateOnSupportedServiceAndNeverOriginal() = runTest {
        val onNetflix = card(2, "On Netflix")
        val onMax = card(3, "On Max", MediaType.TV)
        val rentOnly = card(4, "Rent Only")
        val otherService = card(5, "Other Service")
        val freeOnly = card(6, "Free Only")
        val providerError = card(7, "Provider Error")
        val tmdb = Tmdb(
            listOf(original, onNetflix, onMax, rentOnly, otherService, freeOnly, providerError),
            mapOf(
                original.ref to flat(netflix), // i da se gleda, original se nikad ne vraća
                onNetflix.ref to flat(netflix, other),
                onMax.ref to flat(max),
                rentOnly.ref to Availability(emptyList(), listOf(netflix), listOf(netflix)),
                otherService.ref to flat(other),
                freeOnly.ref to Availability(emptyList(), emptyList(), emptyList(), free = listOf(netflix)),
            ),
        )
        var seed = ""
        val finder = SimilarFinder(tmdb, { s: String ->
            seed = s
            AppResult.Ok(
                answer(
                    rec("Original"), rec("On Netflix"), rec("On Netflix"), rec("On Max", MediaType.TV), rec("Rent Only"),
                    rec("Other Service"), rec("Free Only"), rec("Provider Error"), rec("Unknown Title"),
                ),
            )
        })
        val out = finder.find(listOf(original)) as SimilarFinder.Outcome.Found
        assertEquals(listOf(onNetflix, onMax), out.suggestions.map { it.card })
        assertEquals("Because it is similar.", out.suggestions.first().reason)
        assertEquals(setOf(onNetflix.ref, onMax.ref), out.availability.keys)
        assertTrue(seed.contains("Original"))
        // Original isključen pre dostupnosti, duplikat jednom: 6 watch/providers poziva (bez originala i nepoznatog).
        assertEquals(6, tmdb.providerCalls)
    }

    @Test fun atMostEightResults() = runTest {
        val cards = (10 until 25).map { card(it, "Title $it") }
        val tmdb = Tmdb(cards, cards.associate { it.ref to flat(netflix) })
        val finder = SimilarFinder(tmdb, { _: String -> AppResult.Ok(answer(*cards.map { rec(it.title) }.toTypedArray())) })
        val out = finder.find(listOf(original)) as SimilarFinder.Outcome.Found
        assertEquals(SimilarFinder.MAX_RESULTS, out.suggestions.size)
        assertEquals(cards.take(8), out.suggestions.map { it.card })
        assertTrue("najviše ${SimilarFinder.MAX_CANDIDATES} kandidata ide u TMDB", tmdb.providerCalls <= SimilarFinder.MAX_CANDIDATES)
        assertTrue(tmdb.searches <= 2 * SimilarFinder.MAX_CANDIDATES)
    }

    @Test fun emptyAnswerIsFoundNothing() = runTest {
        val finder = SimilarFinder(Tmdb(emptyList(), emptyMap()), { _: String -> AppResult.Ok(answer()) })
        assertEquals(SimilarFinder.Outcome.Found(emptyList(), emptyMap()), finder.find(listOf(original)))
    }

    @Test fun claudeErrorIsUnavailable() = runTest {
        val finder = SimilarFinder(Tmdb(emptyList(), emptyMap()), { _: String -> AppResult.Err(AppError.ServiceDown(Backend.ANTHROPIC)) })
        assertEquals(SimilarFinder.Outcome.Unavailable(AppError.ServiceDown(Backend.ANTHROPIC)), finder.find(listOf(original)))
    }

    @Test fun claudeDeadlineIsTimeoutOnVirtualTime() = runTest {
        val finder = SimilarFinder(Tmdb(emptyList(), emptyMap()), { _: String ->
            delay(60_000)
            AppResult.Ok(answer())
        })
        assertEquals(SimilarFinder.Outcome.Unavailable(AppError.Timeout(Backend.ANTHROPIC)), finder.find(listOf(original)))
    }

    @Test fun noOriginalsNoClaudeCall() = runTest {
        var calls = 0
        val finder = SimilarFinder(Tmdb(emptyList(), emptyMap()), { _: String -> calls++; AppResult.Ok(answer()) })
        assertEquals(SimilarFinder.Outcome.Found(emptyList(), emptyMap()), finder.find(emptyList()))
        assertEquals(0, calls)
    }

    @Test fun seedHasAtMostThreeTitlesOnOneLineEach() {
        val seed = SimilarFinder.seedText(
            listOf(
                TitleCard(TitleRef(MediaType.TV, 1), "Money\nHeist", "La casa de papel", 2017, "o", null),
                card(2, "B"), card(3, "C"), card(4, "D"),
            ),
        )
        assertTrue(seed.contains("- Money Heist (2017; tv; original title: La casa de papel)"))
        assertTrue(seed.contains("- C (2010; movie)"))
        assertFalse(seed.contains("- D"))
        assertEquals(4, seed.lines().size)
    }

    // --- SpendGuard (AD-4): limit Off ili dostignut -> nijedan zahtev ka Claude-u ---

    private val clock = MutableClock(Instant.parse("2026-12-18T20:00:00Z"))
    private val settings = FakeSettings()
    private val ledger = FakeLedger()
    private val guard = SpendGuard(settings, ledger, clock)

    private class CountingPort(val reply: ClaudeReply) : SimilarPort, RecommendationPort {
        var calls = 0
        override suspend fun similar(seed: String, model: String): ClaudeReply { calls++; return reply }
        override suspend fun ask(query: String, model: String): ClaudeReply = error("nije potrebno")
    }

    @Test fun limitOffSendsNoClaudeRequest() = runTest {
        settings.setLimit(SpendLimit.Off)
        val port = CountingPort(ClaudeReply.Answered(answer(), ClaudeUsage(ClaudeModels.HAIKU, 1, 1)))
        val tmdb = Tmdb(emptyList(), emptyMap())
        val out = SimilarFinder(tmdb, GuardedClaude(port, guard, settings), port).find(listOf(original))
        assertEquals(SimilarFinder.Outcome.Unavailable(AppError.LimitOff), out)
        assertEquals(0, port.calls)
        assertEquals(0, tmdb.searches + tmdb.providerCalls)
        assertEquals(0L, ledger.months[YearMonth.of(2026, 12)] ?: 0L)
    }

    @Test fun answeredSimilarIsBookedThroughSpendGuard() = runTest {
        settings.setLimit(SpendLimit.DEFAULT)
        val port = CountingPort(ClaudeReply.Answered(answer(), ClaudeUsage(ClaudeModels.HAIKU, 1500, 400)))
        SimilarFinder(Tmdb(emptyList(), emptyMap()), GuardedClaude(port, guard, settings), port).find(listOf(original))
        assertEquals(1, port.calls)
        assertEquals(350L, ledger.months[YearMonth.of(2026, 12)])
        assertEquals(0L, guard.status.value.reservedMicros)
    }

    // --- Adapter: isti endpoint i šema, drugi prompt; do 12 predloga; ključ nikad u odgovoru ---

    @Test fun clientSendsSimilarPromptAndParsesUpToTwelve() = runBlocking {
        MockWebServer().use { server ->
            val recs = (1..14).joinToString(",") {
                """{\"title\":\"T$it\",\"original_title\":\"T$it\",\"year\":2010,\"media_type\":\"movie\",\"reason\":\"r\"}"""
            }
            server.enqueue(
                MockResponse.Builder().code(200).body(
                    """{"model":"claude-haiku-5-5","stop_reason":"end_turn","content":[{"type":"text","text":"{\"intent\":\"recommend\",\"search_queries\":[],\"recommendations\":[$recs]}"}],"usage":{"input_tokens":700,"output_tokens":600}}""",
                ).build(),
            )
            server.start()
            val client = ClaudeClient(Http.client(), FakeKeys(KeyKind.ANTHROPIC to KeyLeakTest.GOOD_ANTHROPIC), server.url("/v1/messages").toString(), FixedRegion("DE"))
            val reply = withTimeout(10_000) { client.similar("Searched titles:\n- Dark (2017; tv)", ClaudeModels.HAIKU) } as ClaudeReply.Answered
            assertEquals(ClaudeClient.SIMILAR_MAX, reply.answer.recommendations.size)
            val body = server.takeRequest().body!!.utf8()
            assertTrue(body.contains("Germany (DE)"))
            assertTrue(body.contains("Never return any of the searched titles"))
            assertTrue(body.contains("json_schema"))
            assertTrue(body.contains("Dark (2017; tv)"))
            assertFalse(reply.toString().contains(KeyLeakTest.GOOD_ANTHROPIC))
        }
    }

    @Test fun similarPromptIsShortAndNamesCountry() {
        for (code in listOf("RS", "DE", "US", "")) assertTrue(ClaudePrompt.similarSystem(code).length <= 6_000)
        assertTrue(ClaudePrompt.similarSystem("RS").contains("streaming in Serbia (RS)"))
    }
}
