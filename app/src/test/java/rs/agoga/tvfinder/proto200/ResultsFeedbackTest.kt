package rs.agoga.tvfinder.proto200

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyShape
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.QueryState
import rs.agoga.tvfinder.domain.model.RegionSource
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.Suggestion
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.usecase.CardWhereFormatter
import rs.agoga.tvfinder.domain.usecase.CardWhereLine
import rs.agoga.tvfinder.domain.usecase.RegionDetector
import rs.agoga.tvfinder.domain.usecase.TitleRanking
import rs.agoga.tvfinder.ui.focus.Direction
import rs.agoga.tvfinder.ui.search.SearchFocus
import rs.agoga.tvfinder.ui.search.SearchPhase
import rs.agoga.tvfinder.ui.search.SearchUiState
import rs.agoga.tvfinder.ui.search.SearchViewModel
import rs.agoga.tvfinder.ui.components.cardKey
import rs.agoga.tvfinder.ui.search.searchConsumesBack
import rs.agoga.tvfinder.ui.search.searchRedirect

/** Aleksandrove primedbe sa TV-a (#200, #202): rangiranje, red „gde se gleda“, ključevi, region, Back. */
class ResultsFeedbackTest {
    private fun card(id: Int, title: String, popularity: Double = 1.0, votes: Int = 100, poster: String? = "/p.jpg") =
        TitleCard(TitleRef(MediaType.MOVIE, id), title, title, 2000, "", poster, popularity, votes)

    private val netflix = Provider(8, "Netflix", "/n.jpg")
    private val netflixAds = Provider(1796, "Netflix basic with Ads", "/na.jpg")
    private val max = Provider(1899, "HBO Max", "/m.jpg")
    private val disney = Provider(337, "Disney Plus", "/d.jpg")
    private val sky = Provider(1773, "SkyShowtime", "/s.jpg")
    private val apple = Provider(2, "Apple TV", "/a.jpg")

    @Test fun ranking_exactThenPrefixThenRest_noiseDropped() {
        val voyage = card(1, "Voyage of a Hand", popularity = 50.0, votes = 3, poster = null)
        val partTwo = card(2, "Dune: Part Two", popularity = 300.0)
        val dune2021 = card(3, "Dune", popularity = 200.0)
        val dune1984 = card(4, "Dune", popularity = 40.0)
        val dunes = card(5, "The Dunes", popularity = 900.0)
        val ranked = TitleRanking.rank("dune", listOf(voyage, dunes, dune1984, partTwo, dune2021))
        assertEquals(listOf(3, 4, 2, 5), ranked.map { it.ref.tmdbId })
        // bez plakata ali sa dosta glasova ostaje
        assertEquals(1, TitleRanking.rank("x", listOf(card(9, "Old", votes = 5, poster = null))).size)
        assertEquals(3, TitleRanking.relevance(TitleRanking.normalize("Šogun"), card(10, "Shōgun").copy(originalTitle = "Sogun")))
    }

    @Test fun providerLine_installedFirst_dedupedPerService_max3() {
        val a = CardWhereFormatter.summarize(Availability(listOf(netflix, netflixAds), emptyList(), emptyList()), emptySet())
        assertEquals(CardWhereLine.Streaming(listOf("Netflix")), a.line)
        assertEquals("Netflix", CardWhereFormatter.streamingText((a.line as CardWhereLine.Streaming).names))

        val b = CardWhereFormatter.summarize(Availability(listOf(sky, disney, max), emptyList(), emptyList()), setOf(ServiceId.DISNEY_PLUS))
        assertEquals(listOf("Disney+", "Max", "SkyShowtime"), b.logos.map { it.name })
        assertEquals(listOf(true, false, false), b.logos.map { it.installed })
        assertEquals("Disney+ · Max · SkyShowtime", CardWhereFormatter.streamingText((b.line as CardWhereLine.Streaming).names))
        assertEquals("A · B · C +2", CardWhereFormatter.streamingText(listOf("A", "B", "C", "D", "E")))

        val ads = CardWhereFormatter.summarize(Availability(emptyList(), emptyList(), emptyList(), ads = listOf(max)), emptySet())
        assertEquals(CardWhereLine.Streaming(listOf("Max")), ads.line)
        val rent = CardWhereFormatter.summarize(Availability(emptyList(), listOf(apple), listOf(apple)), emptySet())
        assertEquals(CardWhereLine.RentBuy, rent.line)
        assertEquals(1, rent.logos.size)
        assertEquals(CardWhereLine.NotStreaming, CardWhereFormatter.summarize(Availability.NONE, emptySet()).line)
    }

    @Test fun keyShape_rejectsTruncatedOrCapitalizedKeys() {
        val tmdbOk = "eyJ" + "x".repeat(120)
        assertTrue(KeyShape.looksComplete(KeyKind.TMDB, tmdbOk))
        assertFalse(KeyShape.looksComplete(KeyKind.TMDB, "eyJ" + "x".repeat(40)))
        assertFalse("tastatura je napravila veliko slovo", KeyShape.looksComplete(KeyKind.TMDB, "EyJ" + "x".repeat(120)))
        val anthropicPrefix = "sk-" + "ant-"
        assertTrue(KeyShape.looksComplete(KeyKind.ANTHROPIC, anthropicPrefix + "NOTREAL"))
        assertFalse(KeyShape.looksComplete(KeyKind.ANTHROPIC, "Sk-" + "ant-NOTREAL"))
        assertFalse(KeyShape.looksComplete(KeyKind.ANTHROPIC, anthropicPrefix))
    }

    @Test fun region_timeZoneFirst_thenLocale_thenRs() {
        val zones = mapOf("Europe/Belgrade" to "RS", "Europe/Berlin" to "DE", "Etc/UTC" to "001")
        val lookup = { id: String -> zones[id] }
        // Aleksandrov TV: zona Beograd, jezik en-GB -> RS, ne GB.
        assertEquals("RS", RegionDetector.detect("Europe/Belgrade", lookup, "GB").code)
        assertEquals(RegionSource.TIME_ZONE, RegionDetector.detect("Europe/Berlin", lookup, "GB").source)
        assertEquals("GB", RegionDetector.detect("Etc/UTC", lookup, "GB").code)
        assertEquals(RegionSource.LOCALE, RegionDetector.detect("Nowhere/X", { throw IllegalArgumentException() }, "gb").source)
        assertEquals(RegionSource.DEFAULT, RegionDetector.detect(null, lookup, "").source)
        assertEquals("RS", RegionDetector.detect(null, lookup, null).code)
    }

    @Test fun regionFilter_hidesRentOnlyAndUnavailable_showAllRestores() {
        val streams = card(1, "Dune")
        val rentOnly = card(2, "Dune 1984")
        val unknown = card(3, "Dune Doc") // nema podatka (greška) -> ne skriva se
        val av = mapOf(
            streams.ref to Availability(listOf(max), emptyList(), emptyList()),
            rentOnly.ref to Availability(emptyList(), listOf(apple), emptyList()),
        )
        val qs = QueryState(1, listOf(streams, rentOnly, unknown), emptyList(), ClaudeStatus.Done, tmdbDone = true, availability = av)
        val filtered = SearchViewModel.reduce("dune", qs) as SearchPhase.Results
        assertEquals(listOf(1, 3), filtered.titles.map { it.ref.tmdbId })
        assertEquals(1, filtered.hiddenCount)
        val all = SearchViewModel.reduce("dune", qs, showAll = true) as SearchPhase.Results
        assertEquals(3, all.titles.size)

        val none = qs.copy(titles = listOf(rentOnly))
        assertEquals(SearchPhase.NothingStreaming("dune", null), SearchViewModel.reduce("dune", none))
        // dok Claude još radi, nije „ništa se ne gleda“
        assertTrue(SearchViewModel.reduce("dune", none.copy(claude = ClaudeStatus.Pending)) is SearchPhase.Loading)
    }

    @Test fun focus_upFromFirstResultRowGoesToQuery_backReturnsToQueryOnce() {
        // Premium v2 (DESIGN.md #240): naslovi su jedan vodoravni red, pa i 8. kartica ide gore u polje upita.
        val titles = (1..8).map { card(it, "T$it") }
        val state = SearchUiState(phase = SearchPhase.Results("t", titles, emptyList(), false, null))
        val firstRowLast = cardKey(SearchFocus.TITLE, titles[5])
        assertEquals(SearchFocus.QUERY, searchRedirect(state, firstRowLast, Direction.UP))
        assertEquals(SearchFocus.QUERY, searchRedirect(state, cardKey(SearchFocus.TITLE, titles[7]), Direction.UP))
        assertNull(searchRedirect(state, firstRowLast, Direction.DOWN))
        // Sa predlozima: red naslova ide normalno gore u red predloga, a tek red predloga u polje upita.
        val withSuggestions = SearchUiState(
            phase = SearchPhase.Results("t", titles, listOf(Suggestion(card(9, "S9"), "why")), false, null),
        )
        assertNull("red naslova ide normalno u red predloga", searchRedirect(withSuggestions, cardKey(SearchFocus.TITLE, titles[6]), Direction.UP))
        assertEquals(SearchFocus.QUERY, searchRedirect(withSuggestions, cardKey(SearchFocus.SUGGESTION, card(9, "S9")), Direction.UP))
        assertTrue(searchConsumesBack(state, firstRowLast))
        assertFalse("drugi Back izlazi", searchConsumesBack(state, SearchFocus.QUERY))
        assertFalse(searchConsumesBack(SearchUiState(), SearchFocus.SETTINGS))
    }
}
