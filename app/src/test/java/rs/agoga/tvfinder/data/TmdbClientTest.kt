package rs.agoga.tvfinder.data

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.tmdb.TmdbClient
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.usecase.AvailabilityResolver

class TmdbClientTest {
    private val server = MockWebServer()
    private val keys = FakeKeys(KeyKind.TMDB to "test-token-NOTREAL")
    private lateinit var client: TmdbClient

    @Before fun setUp() {
        server.start()
        client = TmdbClient(Http.client(), keys, server.url("/3/").toString(), FixedRegion("RS"))
    }

    @After fun tearDown() = server.close()

    private fun respond(code: Int, body: String) = server.enqueue(MockResponse.Builder().code(code).body(body).build())
    private fun <T> run(block: suspend () -> T): T = runBlocking { withTimeout(5_000) { block() } }

    @Test fun searchMultiKeepsMoviesAndTvAndSendsBearer() {
        respond(200, SEARCH_MULTI)
        val r = run { client.searchMulti("dark") } as AppResult.Ok
        assertEquals(listOf("Dark", "Dark City"), r.value.map { it.title })
        val dark = r.value.first()
        assertEquals(TitleRef(MediaType.TV, 70523), dark.ref)
        assertEquals(2017, dark.year)
        assertEquals("/apougTi.jpg", dark.posterPath)
        assertNull(r.value[1].posterPath)
        val req = server.takeRequest()
        assertEquals("Bearer test-token-NOTREAL", req.headers["Authorization"])
        assertEquals("/3/search/multi", req.url.encodedPath)
        assertEquals("dark", req.url.queryParameter("query"))
        assertEquals("en-US", req.url.queryParameter("language"))
    }

    @Test fun typedSearchUsesYearParameter() {
        respond(200, """{"results":[{"id":1,"title":"Coherence","release_date":"2013-09-19"}]}""")
        val r = run { client.search("Coherence", MediaType.MOVIE, 2013) } as AppResult.Ok
        assertEquals(MediaType.MOVIE, r.value.single().ref.mediaType)
        val req = server.takeRequest()
        assertEquals("/3/search/movie", req.url.encodedPath)
        assertEquals("2013", req.url.queryParameter("year"))
    }

    @Test fun detailsParseProvidersRsTranslationAndWikidata() {
        respond(200, DETAILS_TV)
        val ref = TitleRef(MediaType.TV, 71446)
        val d = (run { client.details(ref) } as AppResult.Ok).value
        assertEquals("Money Heist", d.card.title)
        assertEquals("La casa de papel", d.card.originalTitle)
        assertEquals("Kuća od papira", d.serbianTitle)
        assertEquals(5, d.numberOfSeasons)
        assertEquals("Q27983296", d.wikidataId)
        assertEquals(listOf(1796), d.availabilityRs.flatrate.map { it.providerId })
        assertEquals(listOf(ServiceId.NETFLIX), AvailabilityResolver.resolve(d.availabilityRs).subscription)
        assertEquals(
            "watch/providers,external_ids,translations",
            server.takeRequest().url.queryParameter("append_to_response"),
        )
        // Drugi poziv ide iz keša.
        run { client.details(ref) }
        assertEquals(1, server.requestCount)
    }

    @Test fun detailsWithoutRsAreNotAvailableInSerbia() {
        respond(200, """{"id":5,"title":"X","watch/providers":{"results":{"US":{"flatrate":[{"provider_id":8}]}}}}""")
        val d = (run { client.details(TitleRef(MediaType.MOVIE, 5)) } as AppResult.Ok).value
        assertTrue(AvailabilityResolver.resolve(d.availabilityRs).notAvailableInSerbia)
        assertNull(d.numberOfSeasons)
    }

    @Test fun unauthorizedMarksKeyRejected() {
        respond(401, """{"status_code":7}""")
        assertEquals(AppResult.Err(AppError.KeyRejected(Backend.TMDB)), run { client.searchMulti("x") })
        assertTrue(keys.state(KeyKind.TMDB).value is KeyState.Rejected)
    }

    @Test fun errorsMapToAppError() {
        respond(429, "")
        assertEquals(AppResult.Err(AppError.RateLimited(Backend.TMDB)), run { client.searchMulti("x") })
        respond(503, "")
        assertEquals(AppResult.Err(AppError.ServiceDown(Backend.TMDB)), run { client.searchMulti("x") })
        respond(200, "not json")
        assertEquals(AppResult.Err(AppError.BadResponse(Backend.TMDB)), run { client.searchMulti("x") })
    }

    @Test fun missingKeyNeverCallsServer() {
        val c = TmdbClient(Http.client(), FakeKeys(), server.url("/3/").toString(), FixedRegion("RS"))
        assertEquals(AppResult.Err(AppError.KeyMissing(Backend.TMDB)), run { c.searchMulti("x") })
        assertEquals(0, server.requestCount)
    }

    private companion object {
        const val SEARCH_MULTI = """{"page":1,"results":[
          {"id":70523,"media_type":"tv","name":"Dark","original_name":"Dark","first_air_date":"2017-12-01","overview":"A missing child.","poster_path":"/apougTi.jpg","extra":1},
          {"id":99,"media_type":"person","name":"Dark Person"},
          {"id":2666,"media_type":"movie","title":"Dark City","release_date":"1998-02-27","poster_path":null}
        ]}"""
        const val DETAILS_TV = """{"id":71446,"name":"Money Heist","original_name":"La casa de papel",
          "first_air_date":"2017-05-02","overview":"Eight thieves.","poster_path":"/reEMJA1.jpg","number_of_seasons":5,
          "watch/providers":{"results":{"RS":{"link":"x","flatrate":[{"provider_id":1796,"provider_name":"Netflix basic with Ads","logo_path":"/a.jpg"}]}}},
          "external_ids":{"imdb_id":"tt6468322","wikidata_id":"Q27983296"},
          "translations":{"translations":[{"iso_639_1":"de","data":{"name":"Haus des Geldes"}},{"iso_639_1":"sr","data":{"name":"Kuća od papira"}}]}}"""
    }
}
