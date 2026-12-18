package rs.agoga.tvfinder.data

import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.selfcheck.SelfCheckClient
import rs.agoga.tvfinder.data.wikidata.WikidataClient
import rs.agoga.tvfinder.domain.model.CheckOutcome
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.port.InstalledAppsPort

/**
 * Priča 5.5: samoprovera na uređaju. Samo MockWebServer, nikad pravi TMDB, Wikidata ni Anthropic.
 * Glavni dokaz (pouka #218): samoprovera ide kroz ISTI OkHttpClient i šalje ISTI User-Agent kao aplikacija.
 */
class SelfCheckClientTest {
    private val server = MockWebServer().apply { start() }

    @After fun tearDown() = server.close()

    /** Lažan TMDB token: dovoljno dug, samo dozvoljeni znakovi, očigledno nije pravi. */
    private val token = "NOTREAL_tmdb_token_" + "x".repeat(40)

    private val friends = """{"claims":{"P1874":[{"mainsnak":{"datavalue":{"value":"70153404","type":"string"}}}]}}"""

    private class FakeInstalled(var now: Set<ServiceId>) : InstalledAppsPort {
        private val flow = MutableStateFlow<Set<ServiceId>>(emptySet())
        var refreshes = 0
        override val installed: StateFlow<Set<ServiceId>> = flow
        override fun refresh() {
            refreshes++
            flow.value = now
        }
    }

    private fun respond(tmdb: MockResponse, wikidata: MockResponse) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.url.encodedPath.endsWith("/configuration")) tmdb else wikidata
        }
    }

    private fun ok(body: String = "{}") = MockResponse.Builder().code(200).body(body).build()
    private fun code(c: Int) = MockResponse.Builder().code(c).body("telo greške se ne prikazuje").build()

    private fun selfCheck(
        http: OkHttpClient = Http.client(),
        keys: FakeKeys = FakeKeys(KeyKind.TMDB to token),
        installed: InstalledAppsPort = FakeInstalled(setOf(ServiceId.NETFLIX)),
    ) = SelfCheckClient(
        http, keys,
        tmdbBaseUrl = server.url("/3/").toString(),
        wikidataApiUrl = server.url("/w/api.php").toString(),
        installedApps = installed,
    )

    private fun recorded(): List<RecordedRequest> = List(server.requestCount) { server.takeRequest() }

    @Test fun selfCheck55_usesTheAppsOkHttpClientAndTheAppsUserAgent() {
        respond(ok(), ok(friends))
        // Klijent aplikacije (Http.client(), kao u AppContainer-u) sa brojačem: svaki zahtev samoprovere mora kroz njega.
        val seen = AtomicInteger()
        val appClient = Http.client().newBuilder().addInterceptor { chain -> seen.incrementAndGet(); chain.proceed(chain.request()) }.build()
        val report = runBlocking { selfCheck(http = appClient).run() }
        assertEquals(CheckOutcome.Ok, report.tmdb)
        assertEquals(CheckOutcome.Ok, report.wikidata)
        assertEquals("oba zahteva idu kroz dati (deljeni) klijent", 2, seen.get())

        val requests = recorded()
        val wiki = requests.single { it.url.encodedPath == "/w/api.php" }
        assertEquals("wbgetclaims", wiki.url.queryParameter("action"))
        assertEquals("Q79784", wiki.url.queryParameter("entity"))
        assertEquals("P1874", wiki.url.queryParameter("property"))
        assertEquals(Http.USER_AGENT, wiki.headers["User-Agent"])
        assertEquals(Http.USER_AGENT, wiki.headers["Api-User-Agent"])
        val tmdb = requests.single { it.url.encodedPath == "/3/configuration" }
        assertEquals("Bearer $token", tmdb.headers["Authorization"])

        // Isti zahtev kao kad aplikacija traži Netflix ID: ista zaglavlja i isti upit.
        runBlocking { WikidataClient(appClient, server.url("/w/api.php").toString()).netflixId("Q79784") }
        val app = server.takeRequest()
        assertEquals(app.headers["User-Agent"], wiki.headers["User-Agent"])
        assertEquals(app.headers["Api-User-Agent"], wiki.headers["Api-User-Agent"])
        assertEquals(app.url.query, wiki.url.query)
    }

    @Test fun selfCheck55_sourceHasNoOwnClientNoOwnUserAgentAndNoClaude() {
        val src = File("src/main/java/rs/agoga/tvfinder/data/selfcheck/SelfCheckClient.kt").readText()
        val code = src.lines().filterNot { it.trim().startsWith("*") || it.trim().startsWith("//") || it.trim().startsWith("/**") }.joinToString("\n")
        assertFalse("svoj klijent", code.contains("OkHttpClient.Builder") || code.contains("Http.client(") || code.contains("newBuilder()\n            .addInterceptor"))
        assertFalse("svoj User-Agent", code.contains("User-Agent"))
        assertTrue("Wikidata zahtev pravi WikidataClient", code.contains("WikidataClient.claimsRequest("))
        assertFalse("Claude se ne zove", Regex("(?i)anthropic|claude").containsMatchIn(code))
        val container = File("src/main/java/rs/agoga/tvfinder/di/AppContainer.kt").readText()
        assertTrue("AppContainer daje deljeni http", container.contains("SelfCheckClient(http, keys, TMDB_API, WIKIDATA_API, installedApps)"))
    }

    @Test fun selfCheck55_httpErrorsShowOnlyTheCode_andKeyStateIsUntouched() {
        respond(code(401), code(403))
        val keys = FakeKeys(KeyKind.TMDB to token)
        val report = runBlocking { selfCheck(keys = keys).run() }
        assertEquals(CheckOutcome.Http(401), report.tmdb)
        assertEquals(CheckOutcome.Http(403), report.wikidata)
        assertTrue("samoprovera ne menja stanje ključa", keys.state(KeyKind.TMDB).value is KeyState.Saved)
        assertFalse("ključ nikad u izveštaju", report.toString().contains(token.takeLast(8)))
        assertFalse("telo nikad u izveštaju", report.toString().contains("telo"))
    }

    @Test fun selfCheck55_noKeyMeansNoTmdbRequest() {
        respond(ok(), ok(friends))
        val report = runBlocking { selfCheck(keys = FakeKeys()).run() }
        assertEquals(CheckOutcome.NoKey, report.tmdb)
        assertEquals(CheckOutcome.Ok, report.wikidata)
        assertTrue(recorded().none { it.url.encodedPath.endsWith("/configuration") })
    }

    @Test fun selfCheck55_keyWithForbiddenCharIsNotSent() {
        respond(ok(), ok(friends))
        val report = runBlocking { selfCheck(keys = FakeKeys(KeyKind.TMDB to "NOTREAL\nnext")).run() }
        assertEquals(CheckOutcome.KeyUnusable, report.tmdb)
        assertTrue(recorded().none { it.url.encodedPath.endsWith("/configuration") })
    }

    @Test fun selfCheck55_wikidataWithoutNetflixIdIsUnexpected() {
        respond(ok(), ok("""{"claims":{}}"""))
        assertEquals(CheckOutcome.Unexpected, runBlocking { selfCheck().run() }.wikidata)
    }

    @Test fun selfCheck55_unreachableHostIsNoNetwork() {
        val dead = MockWebServer().apply { start() }
        val base = dead.url("/")
        dead.close()
        val check = SelfCheckClient(
            Http.client(), FakeKeys(KeyKind.TMDB to token),
            tmdbBaseUrl = base.resolve("3/").toString(), wikidataApiUrl = base.resolve("w/api.php").toString(),
            installedApps = FakeInstalled(emptySet()),
        )
        val report = runBlocking { check.run() }
        assertEquals(CheckOutcome.NoNetwork, report.tmdb)
        assertEquals(CheckOutcome.NoNetwork, report.wikidata)
    }

    @Test fun selfCheck55_servicesComeFromTheWholeCatalogAfterRefresh() {
        respond(ok(), ok(friends))
        val installed = FakeInstalled(setOf(ServiceId.MAX))
        val report = runBlocking { selfCheck(installed = installed).run() }
        assertEquals(1, installed.refreshes)
        // Svaka usluga iz kataloga, redom iz kataloga (Prime Video i Apple TV ulaze sami kad uđu u katalog).
        assertEquals(ServiceCatalog.all, report.services.map { it.service })
        assertEquals(ServiceCatalog.all.map { it.id == ServiceId.MAX }, report.services.map { it.installed })
    }
}
