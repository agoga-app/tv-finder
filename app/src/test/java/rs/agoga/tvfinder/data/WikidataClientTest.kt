package rs.agoga.tvfinder.data

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.wikidata.WikidataClient
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner

class WikidataClientTest {
    private val server = MockWebServer().apply { start() }
    private val client = WikidataClient(Http.client(), server.url("/w/api.php").toString())

    @After fun tearDown() = server.close()

    @Test fun readsP1874AndCaches() {
        server.enqueue(MockResponse.Builder().code(200).body(
            """{"claims":{"P1874":[{"mainsnak":{"snaktype":"value","property":"P1874","datavalue":{"value":"80192098","type":"string"}}}]}}""",
        ).build())
        assertEquals("80192098", runBlocking { client.netflixId("Q27983296") })
        assertEquals("80192098", runBlocking { client.netflixId("Q27983296") })
        assertEquals(1, server.requestCount)
        val req = server.takeRequest()
        assertEquals("wbgetclaims", req.url.queryParameter("action"))
        assertEquals("P1874", req.url.queryParameter("property"))
        assertEquals("Q27983296", req.url.queryParameter("entity"))
        assertEquals(Http.USER_AGENT, req.headers["User-Agent"])
        assertEquals(Http.USER_AGENT, req.headers["Api-User-Agent"])
        assertEquals(
            LaunchPlan.TitleLink(
                rs.agoga.tvfinder.domain.model.ServiceId.NETFLIX,
                "https://www.netflix.com/title/80192098?source=30",
                mapOf("source" to "30"),
            ),
            LaunchPlanner.netflixTitleLink("80192098"),
        )
    }

    @Test fun missingClaimOrErrorIsNull() {
        server.enqueue(MockResponse.Builder().code(200).body("""{"claims":{}}""").build())
        assertNull(runBlocking { client.netflixId("Q1") })
        server.enqueue(MockResponse.Builder().code(429).body("").build())
        assertNull(runBlocking { client.netflixId("Q2") })
        assertNull(runBlocking { client.netflixId("not-a-q") })
        assertEquals(2, server.requestCount)
    }

    @Test fun userAgentFollowsWikimediaPolicy() {
        // 0.7-pilot: ime/verzija, kontakt (javni repo, bez ličnih podataka), pa biblioteka.
        // N8: proverava se oblik, ne broj; verzija je baš versionName iz build.gradle.kts.
        val shape = Regex("""^TVFinder/(\S+) \(https://github\.com/agoga-app/tv-finder\) okhttp/(\d+\.\d+\.\d+\S*)$""")
        val m = shape.matchEntire(Http.USER_AGENT)
        assertTrue(Http.USER_AGENT, m != null)
        val versionName = Regex("""versionName\s*=\s*"([^"]+)"""").find(java.io.File("build.gradle.kts").readText())!!.groupValues[1]
        assertEquals(versionName, m!!.groupValues[1])
        assertEquals(rs.agoga.tvfinder.BuildConfig.VERSION_NAME, m.groupValues[1])
        assertEquals(okhttp3.OkHttp.VERSION, m.groupValues[2])
    }

    @Test fun forbiddenIsNeverCachedAsNoId() {
        // TV (0.5-pilot, TVF-PLAN): ivica Wikimedie je vraćala 403; to nije „nema ID-ja“ i ne sme da se pamti.
        server.enqueue(MockResponse.Builder().code(403).body("Please set a user-agent and respect our robot policy").build())
        assertNull(runBlocking { client.netflixId("Q79784") })
        server.enqueue(MockResponse.Builder().code(200).body(
            """{"claims":{"P1874":[{"mainsnak":{"datavalue":{"value":"70153404","type":"string"}}}]}}""",
        ).build())
        assertEquals("70153404", runBlocking { client.netflixId("Q79784") })
        assertEquals(2, server.requestCount)
    }

    // ---- M4 (pregled 5.1, #250): jedina zaštita između javno izmenljivog Wikidata i VIEW namere ----

    private fun claims(property: String, vararg values: String) =
        """{"claims":{"$property":[""" + values.joinToString(",") { v ->
            """{"mainsnak":{"datavalue":{"value":${Http.json.encodeToString(kotlinx.serialization.json.JsonPrimitive(v))},"type":"string"}}}"""
        } + "]}}"

    private val uuid = "12345678-9abc-def0-1234-56789abcdef0"

    @Test fun m4_maxIdAcceptsOnlyTheTwoKnownShapes() {
        assertEquals("movie/$uuid", WikidataClient.parseMax(claims("P8298", "movie/$uuid")))
        assertEquals("show/$uuid", WikidataClient.parseMax(claims("P8298", "show/$uuid")))
        assertEquals("feature/urn:hbo:feature:GXdbR_gOXWJuAuwEAACVH", WikidataClient.parseMax(claims("P8298", "feature/urn:hbo:feature:GXdbR_gOXWJuAuwEAACVH")))
        assertEquals("novi oblik ima prednost", "show/$uuid", WikidataClient.parseMax(claims("P8298", "series/urn:hbo:series:GVU2cggagzYNJjhsJATwo", "show/$uuid")))
    }

    @Test fun m4_maxIdRejectsAnythingElse() {
        val bad = listOf(
            "movie/../search",
            "movie/$uuid?x=1",
            "movie/$uuid/x",
            "movie/$uuid#x",
            "show/" + uuid.uppercase(),
            "show/",
            "movie/$uuid ",
            " movie/$uuid",
            "movie/$uuid\n",
            "episode/$uuid",
            "https://evil.example/movie/$uuid",
            "movie/${uuid.dropLast(1)}",
            "movie/${uuid}0",
            "feature/urn:hbo:feature:abc",
            "feature/urn:hbo:feature:GXdbR/../x",
            "series/urn:hbo:series:" + "a".repeat(41),
            "feature/urn:evil:feature:GXdbR_gOXWJuAuwEAACVH",
        )
        for (v in bad) assertNull(v, WikidataClient.parseMax(claims("P8298", v)))
    }

    @Test fun m4_netflixIdIsOnly3To12Digits() {
        assertEquals("80192098", WikidataClient.parse(claims("P1874", "80192098")))
        assertEquals("123", WikidataClient.parse(claims("P1874", "123")))
        assertEquals("123456789012", WikidataClient.parse(claims("P1874", "123456789012")))
        for (v in listOf("123abc", "12", "1234567890123", "80192098?x=1", "80192098/", " 80192098", "-1", "８０１９２０９８", "")) {
            assertNull(v, WikidataClient.parse(claims("P1874", v)))
        }
        assertEquals("prvi ispravan", "80192098", WikidataClient.parse(claims("P1874", "abc", "80192098")))
    }
}
