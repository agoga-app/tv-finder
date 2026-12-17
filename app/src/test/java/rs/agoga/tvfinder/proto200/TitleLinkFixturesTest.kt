package rs.agoga.tvfinder.proto200

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.data.FakeKeys
import rs.agoga.tvfinder.data.FixedRegion
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.tmdb.TmdbClient
import rs.agoga.tvfinder.data.wikidata.WikidataClient
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.LaunchOutcome
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.LauncherPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import rs.agoga.tvfinder.domain.usecase.AvailabilityResolver
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.ui.title.TitleViewModel
import rs.agoga.tvfinder.ui.title.WhereToWatch

/**
 * #202 item 8: TV je poslao Home umesto Netflix linka za Stranger Things. Ovaj test vozi pravi TmdbClient i
 * WikidataClient preko MockWebServer-a sa oblikom pravih odgovora (TMDB tv 66732 -> Q19798734 -> P1874 80057281),
 * pa proverava da plan JESTE TitleLink; uzrok na TV-u je bio rok od 2 s za Wikidata (vidi pressRetry test).
 * Dune (movie 438631, Q60834962) nema P1874 ni P8298: Max ide na ekran pretrage.
 */
class TitleLinkFixturesTest {
    private val tmdbServer = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.url.encodedPath) {
                "/3/tv/66732" -> ok(STRANGER_THINGS_TV)
                "/3/movie/438631" -> ok(DUNE_MOVIE)
                else -> MockResponse.Builder().code(404).body("{}").build()
            }
        }
        start()
    }
    private val wikiServer = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val q = request.url.queryParameter("entity")
                val p = request.url.queryParameter("property")
                return when {
                    q == "Q19798734" && p == "P1874" -> ok(P1874_STRANGER_THINGS)
                    else -> ok("""{"claims":{}}""")
                }
            }
        }
        start()
    }
    private val tmdb = TmdbClient(Http.client(), FakeKeys(KeyKind.TMDB to "test-token-NOTREAL"), tmdbServer.url("/3/").toString(), FixedRegion("RS"))
    private val wikidata = WikidataClient(Http.client(), wikiServer.url("/w/api.php").toString())
    private val planner = LaunchPlanner(wikidata, maxIds = wikidata)

    @After fun tearDown() {
        tmdbServer.close()
        wikiServer.close()
    }

    private fun <T> run(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    @Test fun strangerThingsTv66732_planIsNetflixTitleLink() {
        val details = (run { tmdb.details(TitleRef(MediaType.TV, 66732)) } as AppResult.Ok).value
        assertEquals("Q19798734", details.wikidataId)
        assertEquals(listOf(ServiceId.NETFLIX), AvailabilityResolver.resolve(details.availability).subscription)
        val plans = run { planner.plans(details, setOf(ServiceId.NETFLIX)) }
        assertEquals(
            listOf(LaunchPlan.TitleLink(ServiceId.NETFLIX, "https://www.netflix.com/title/80057281?source=30", mapOf("source" to "30"))),
            plans,
        )
    }

    @Test fun duneMovie438631_noMaxId_maxGoesToSearchLink() {
        val details = (run { tmdb.details(TitleRef(MediaType.MOVIE, 438631)) } as AppResult.Ok).value
        assertEquals("Q60834962", details.wikidataId)
        val plan = run { planner.plan(ServiceId.MAX, details) }
        assertEquals(LaunchPlan.Home(ServiceId.MAX, "Dune", "https://play.max.com/search?q=Dune"), plan)
        // E3 koristi isti plan (homePlan), naziv sa razmakom je URL-kodiran
        assertEquals("https://play.max.com/search?q=Dune%3A+Part+Two", LaunchPlanner.homePlan(ServiceId.MAX, "Dune: Part Two").searchUri)
        assertEquals(null, LaunchPlanner.homePlan(ServiceId.DISNEY_PLUS, "Dune").searchUri)
    }

    @Test fun maxIdParser_prefersNewMovieShowForm() {
        val body = """{"claims":{"P8298":[
          {"mainsnak":{"datavalue":{"value":"series/urn:hbo:series:GXnAu5AZC5MNVoAEAABvO","type":"string"}}},
          {"mainsnak":{"datavalue":{"value":"show/9ec0e921-f78f-42e9-a461-5237794afd78","type":"string"}}}]}}"""
        assertEquals("show/9ec0e921-f78f-42e9-a461-5237794afd78", WikidataClient.parseMax(body))
        assertEquals(
            "https://play.max.com/movie/dfa50804-e6f6-4fa2-a732-693dbc50527b",
            LaunchPlanner.maxTitleLink("movie/dfa50804-e6f6-4fa2-a732-693dbc50527b").uri,
        )
        assertEquals(null, WikidataClient.parseMax("""{"claims":{"P8298":[{"mainsnak":{"datavalue":{"value":"../evil"}}}]}}"""))
    }

    /** Uzrok sa TV-a: Wikidata nije stigla u roku dok se ekran crtao -> Home. Pritisak dugmeta pita ponovo i otvara link. */
    @Test fun pressRetry_slowWikidataStillOpensTitleLink() {
        // 5.2 §4: virtuelno vreme i rokovi iz LaunchPlanner-a (5 s ekran, 8 s pritisak), ne stvarnih 500/50 ms.
        val details = (run { tmdb.details(TitleRef(MediaType.TV, 66732)) } as AppResult.Ok).value
        runTest {
            var calls = 0
            val slowFirst = object : NetflixIdPort {
                override suspend fun netflixId(wikidataId: String): String {
                    calls++
                    if (calls == 1) delay(LaunchPlanner.SCREEN_DEADLINE_MS + 1_000)
                    return "80057281"
                }
            }
            val launched = mutableListOf<LaunchPlan>()
            val installed = object : InstalledAppsPort {
                override val installed: StateFlow<Set<ServiceId>> = MutableStateFlow(setOf(ServiceId.NETFLIX))
                override fun refresh() = Unit
            }
            // Detalji su već u kešu TmdbClient-a, pa ViewModel ne ide na mrežu i sve teče po virtuelnom satu.
            val vm = TitleViewModel(
                details.card,
                object : rs.agoga.tvfinder.domain.port.TmdbPort by tmdb {},
                installed,
                LaunchPlanner(slowFirst),
                object : LauncherPort { override fun launch(plan: LaunchPlan): LaunchOutcome { launched += plan; return LaunchOutcome.OpenedTitle } },
                backgroundScope,
            )
            advanceTimeBy(LaunchPlanner.SCREEN_DEADLINE_MS + 1)
            val where = vm.state.value.where as WhereToWatch.Buttons
            assertTrue("prvi plan je Home zbog roka", where.buttons.single().plan is LaunchPlan.Home)
            vm.watch(where.buttons.single())
            advanceTimeBy(LaunchPlanner.PRESS_DEADLINE_MS)
            runCurrent()
            assertEquals("https://www.netflix.com/title/80057281?source=30", (launched.single() as LaunchPlan.TitleLink).uri)
            assertEquals(null, vm.state.value.nav)
        }
    }

    private companion object {
        fun ok(body: String) = MockResponse.Builder().code(200).body(body).build()

        const val STRANGER_THINGS_TV = """{"id":66732,"name":"Stranger Things","original_name":"Stranger Things",
          "first_air_date":"2016-07-15","overview":"When a young boy vanishes...","poster_path":"/uOOtwVbSr4QDjAGIifLDwpb2Pdl.jpg",
          "number_of_seasons":5,
          "watch/providers":{"results":{"RS":{"link":"https://www.themoviedb.org/tv/66732-stranger-things/watch?locale=RS",
            "flatrate":[{"logo_path":"/pbpMk2JmcoNnQwx5JGpXngfoWtp.jpg","provider_id":8,"provider_name":"Netflix","display_priority":0}]}}},
          "external_ids":{"imdb_id":"tt4574334","freebase_mid":"/m/0130qkg5","freebase_id":null,"tvdb_id":305288,"tvrage_id":48493,
            "wikidata_id":"Q19798734","facebook_id":"StrangerThingstv","instagram_id":"strangerthingstv","twitter_id":"Stranger_Things"},
          "translations":{"translations":[{"iso_3166_1":"RS","iso_639_1":"sr","data":{"name":"Чудније ствари","overview":""}}]}}"""

        const val DUNE_MOVIE = """{"id":438631,"title":"Dune","original_title":"Dune","release_date":"2021-09-15",
          "overview":"Paul Atreides...","poster_path":"/d5NXSklXo0qyIYkgV94XAgMIckC.jpg",
          "watch/providers":{"results":{"RS":{"link":"x","flatrate":[{"logo_path":"/m.jpg","provider_id":1899,"provider_name":"HBO Max"}]}}},
          "external_ids":{"imdb_id":"tt1160419","wikidata_id":"Q60834962","facebook_id":null},
          "translations":{"translations":[]}}"""

        const val P1874_STRANGER_THINGS = """{"claims":{"P1874":[{"mainsnak":{"snaktype":"value","property":"P1874",
          "datavalue":{"value":"80057281","type":"string"},"datatype":"external-id"},"type":"statement","rank":"normal"}]}}"""
    }
}
