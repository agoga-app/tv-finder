package rs.agoga.tvfinder.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.model.ClaudeIntent
import rs.agoga.tvfinder.domain.model.ClaudeRecommendation
import rs.agoga.tvfinder.domain.model.ClaudeSearchQuery
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Query
import rs.agoga.tvfinder.domain.model.QueryState
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.TmdbPort
import rs.agoga.tvfinder.domain.usecase.QueryRouter
import rs.agoga.tvfinder.domain.usecase.QueryText
import rs.agoga.tvfinder.ui.search.SearchPhase
import rs.agoga.tvfinder.ui.search.SearchViewModel

class QueryRouterTest {
    private fun card(id: Int, title: String, year: Int?, type: MediaType = MediaType.TV) =
        TitleCard(TitleRef(type, id), title, title, year, "", "/p$id.jpg")

    private val dark = card(1, "Dark", 2017)
    private val moneyHeist = card(2, "Money Heist", 2017)
    private val severance = card(3, "Severance", 2022)

    private inner class FakeTmdb(val raw: List<TitleCard> = listOf(dark), val error: AppError? = null) : TmdbPort {
        val searched = mutableListOf<String>()
        override suspend fun searchMulti(query: String): AppResult<List<TitleCard>> {
            searched += query
            return error?.let { AppResult.Err(it) } ?: AppResult.Ok(raw)
        }
        override suspend fun search(query: String, mediaType: MediaType?, year: Int?): AppResult<List<TitleCard>> =
            AppResult.Ok(listOf(moneyHeist, severance, dark).filter { it.title.equals(query, ignoreCase = true) })
        override suspend fun details(ref: TitleRef): AppResult<TitleDetails> = error("nije potrebno")
        override suspend fun watchProviders(ref: TitleRef): AppResult<Availability> = error("nije potrebno")
    }

    /** 5.2 §4: sve pod runTest (virtuelno vreme); toList() se mora završiti sam, bez stvarnog roka. */
    private suspend fun run(router: QueryRouter, text: String): List<QueryState> = router.run(Query(7, text)).toList()

    @Test fun claudeUnavailableFallsBackToTitleSearch() = runTest {
        val router = QueryRouter(FakeTmdb(), { _: String -> AppResult.Err(AppError.SpendLimitReached) })
        val last = run(router, "pusti mi dark").last()
        assertEquals(7L, last.queryId)
        assertEquals(listOf(dark), last.titles)
        assertEquals(ClaudeStatus.Unavailable(AppError.SpendLimitReached), last.claude)
        assertTrue(last.tmdbDone)
    }

    @Test fun claudeDeadlineGivesTimeoutAndKeepsTmdbTitles() = runTest {
        // Rok iz koda (12 s), virtuelno vreme.
        val router = QueryRouter(
            FakeTmdb(),
            { _: String -> delay(60_000); AppResult.Err(AppError.NoNetwork) },
        )
        val last = run(router, "dark").last()
        assertEquals(QueryRouter.CLAUDE_DEADLINE_MS, currentTime)
        assertEquals(listOf(dark), last.titles)
        assertEquals(ClaudeStatus.Unavailable(AppError.Timeout(Backend.ANTHROPIC)), last.claude)
    }

    @Test fun titleIntentPutsClaudeHitsOnTopWithoutDuplicates() = runTest {
        val answer = ClaudeAnswer(
            ClaudeIntent.TITLE,
            listOf(ClaudeSearchQuery("Money Heist", MediaType.TV, null), ClaudeSearchQuery("Dark", null, null)),
            emptyList(),
        )
        val router = QueryRouter(FakeTmdb(), { _: String -> delay(20); AppResult.Ok(answer) })
        val last = run(router, "kuća od papira").last()
        assertEquals(listOf(moneyHeist, dark), last.titles)
        assertEquals(ClaudeStatus.Done, last.claude)
    }

    @Test fun recommendationsResolveByYearPlusMinusOneAndDropMisses() = runTest {
        val answer = ClaudeAnswer(
            ClaudeIntent.RECOMMEND,
            emptyList(),
            listOf(
                ClaudeRecommendation("Severance", "Severance", 2023, MediaType.TV, "Office thriller."),
                ClaudeRecommendation("Dark", "Dark", 2010, MediaType.TV, "Wrong year, dropped."),
                ClaudeRecommendation("Invented Show", "Invented Show", 2020, MediaType.TV, "Does not exist."),
            ),
        )
        val router = QueryRouter(FakeTmdb(), { _: String -> AppResult.Ok(answer) })
        val last = run(router, "nešto napeto").last()
        assertEquals(listOf(severance), last.suggestions.map { it.card })
        assertEquals("Office thriller.", last.suggestions.single().reason)
        assertEquals(listOf(dark), last.titles)
    }

    @Test fun liveSearchNeverCallsClaude() = runTest {
        var called = false
        val router = QueryRouter(FakeTmdb(), { _: String -> called = true; AppResult.Err(AppError.NoNetwork) })
        val last = router.live(Query(1, "dar")).toList().last()
        assertEquals(ClaudeStatus.NotAsked, last.claude)
        assertTrue(!called)
    }

    /** QR-07 (Murat #247, §3 #3): TMDB i Claude oba padnu -> tok se završi, ekran je Failed, ne večni Loading. */
    @Test fun qr07_tmdbAndClaudeBothFailFlowEndsInFailed() = runTest {
        for (tmdbError in listOf(AppError.NoNetwork, AppError.ServiceDown(Backend.TMDB))) {
            val router = QueryRouter(FakeTmdb(error = tmdbError), { _: String -> AppResult.Err(AppError.ServiceDown(Backend.ANTHROPIC)) })
            val last = run(router, "dark").last()
            assertTrue(last.tmdbDone)
            assertTrue(last.titles.isEmpty())
            assertEquals(tmdbError, last.tmdbError)
            assertEquals(ClaudeStatus.Unavailable(AppError.ServiceDown(Backend.ANTHROPIC)), last.claude)
            val phase = SearchViewModel.reduce("dark", last)
            assertTrue("$phase", phase is SearchPhase.Failed)
        }
    }

    @Test fun queryIsCleanedForTmdbAndClipped() {
        assertEquals("dark", QueryText.clean("Pusti mi dark"))
        assertEquals("the office", QueryText.clean("find the office"))
        assertEquals("pusti", QueryText.clean("pusti"))
        assertEquals(300, QueryText.clip("x".repeat(500)).length)
    }
}
