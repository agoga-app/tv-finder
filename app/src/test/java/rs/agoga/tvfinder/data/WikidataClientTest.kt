package rs.agoga.tvfinder.data

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals("TVFinder/0.7 (https://github.com/agoga-app/tv-finder) okhttp/5.5.1", Http.USER_AGENT)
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
}
