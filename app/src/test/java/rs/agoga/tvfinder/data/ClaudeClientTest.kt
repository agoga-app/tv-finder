package rs.agoga.tvfinder.data

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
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
import rs.agoga.tvfinder.data.claude.ClaudePrompt
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeIntent
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.ClaudeUsage
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.port.ClaudeReply

class ClaudeClientTest {
    private val server = MockWebServer()
    private val keys = FakeKeys(KeyKind.ANTHROPIC to "test-key-NOTREAL")
    private lateinit var client: ClaudeClient

    @Before fun setUp() {
        server.start()
        client = ClaudeClient(Http.client(), keys, server.url("/v1/messages").toString(), FixedRegion("RS"))
    }

    @After fun tearDown() = server.close()

    private fun ask(q: String) = runBlocking { withTimeout(5_000) { client.ask(q, ClaudeModels.HAIKU) } }

    private fun message(text: String, stop: String = "end_turn") = """{"id":"msg_1","type":"message","role":"assistant",
        "model":"claude-haiku-5-5","stop_reason":"$stop",
        "content":[{"type":"thinking","thinking":"..."},{"type":"text","text":${Http.json.parseToJsonElement("\"" + text.replace("\"", "\\\"") + "\"")}}],
        "usage":{"input_tokens":1450,"output_tokens":320}}"""

    @Test fun systemPromptFitsReservation() {
        for (code in listOf("RS", "DE", "US", "GB", "BA", "XK", "")) assertTrue(ClaudePrompt.system(code).length <= 6_000)
    }

    /** #208, NFR-7: zemlja iz RegionPort-a, ne fiksna Srbija. */
    @Test fun promptUsesDetectedRegionNotFixedSerbia() {
        val de = ClaudePrompt.system("DE")
        assertTrue(de, de.contains("Germany (DE)"))
        assertFalse(de, Regex("\\bSerbia\\b").containsMatchIn(de))
        assertFalse(de, Regex("\\bRS\\b").containsMatchIn(de))
        assertTrue(ClaudePrompt.system("RS").contains("Serbia (RS)"))
        // Glas je uklonjen u 0.8: prompt ne pominje prepoznavanje govora.
        assertFalse(de, de.contains("speech", ignoreCase = true))
    }

    @Test fun requestBodyCarriesRegionFromPort() {
        val c = ClaudeClient(Http.client(), keys, server.url("/v1/messages").toString(), FixedRegion("AT"))
        server.enqueue(MockResponse.Builder().code(200).body(message("""{"intent":"unclear","search_queries":[],"recommendations":[]}""")).build())
        runBlocking { withTimeout(5_000) { c.ask("x", ClaudeModels.HAIKU) } }
        val system = Http.json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject["system"]!!.jsonPrimitive.content
        assertTrue(system, system.contains("Austria (AT)"))
        assertFalse(system, Regex("\\bSerbia\\b").containsMatchIn(system))
    }

    @Test fun unknownOrBadRegionCodeDoesNotCrash() {
        assertTrue(ClaudePrompt.countryName("ZZ").contains("ZZ"))
        assertEquals("their country", ClaudePrompt.countryName(""))
        assertTrue(ClaudePrompt.countryName("1!").isNotEmpty())
    }

    @Test fun requestFollowsContract() {
        server.enqueue(MockResponse.Builder().code(200).body(message("""{"intent":"unclear","search_queries":[],"recommendations":[]}""")).build())
        ask("x".repeat(500))
        val req = server.takeRequest()
        assertEquals("test-key-NOTREAL", req.headers["x-api-key"])
        assertEquals("2023-06-01", req.headers["anthropic-version"])
        val body = Http.json.parseToJsonElement(req.body!!.utf8()).jsonObject
        assertEquals("claude-haiku-5-5", body["model"]!!.jsonPrimitive.content)
        assertEquals("2048", body["max_tokens"]!!.jsonPrimitive.content)
        val output = body["output_config"]!!.jsonObject
        assertEquals("low", output["effort"]!!.jsonPrimitive.content)
        assertEquals("json_schema", output["format"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertTrue(output["format"]!!.jsonObject["schema"] is JsonObject)
        for (absent in listOf("thinking", "temperature", "top_p", "top_k", "fallbacks")) assertNull(body[absent])
        val content = body["messages"]!!.toString()
        assertTrue(content.contains("x".repeat(300)) && !content.contains("x".repeat(301)))
    }

    @Test fun titleIntentParsed() {
        server.enqueue(MockResponse.Builder().code(200).body(message(
            """{"intent":"title","search_queries":[{"query":"Money Heist","media_type":"tv","year":2017},{"query":"La casa de papel","media_type":"any","year":null}],"recommendations":[]}""",
        )).build())
        val r = ask("kuca od papira") as ClaudeReply.Answered
        assertEquals(ClaudeIntent.TITLE, r.answer.intent)
        assertEquals(listOf("Money Heist", "La casa de papel"), r.answer.searchQueries.map { it.query })
        assertEquals(MediaType.TV, r.answer.searchQueries[0].mediaType)
        assertNull(r.answer.searchQueries[1].mediaType)
        assertEquals(ClaudeUsage("claude-haiku-5-5", 1450, 320), r.usage)
    }

    @Test fun recommendIntentParsedDefensively() {
        val text = "Here you go:\n" + """{"intent":"recommend","search_queries":[],"recommendations":[
            {"title":"Severance","original_title":"Severance","year":2022,"media_type":"tv","reason":"A tense office mystery."},
            {"title":"","original_title":"","year":null,"media_type":"tv","reason":"empty, dropped"},
            {"title":"Bad type","original_title":"Bad type","year":2020,"media_type":"game","reason":"dropped"}]}"""
        server.enqueue(MockResponse.Builder().code(200).body(message(text)).build())
        val r = ask("nesto napeto") as ClaudeReply.Answered
        assertEquals(ClaudeIntent.RECOMMEND, r.answer.intent)
        assertEquals("Severance", r.answer.recommendations.single().title)
        assertEquals(2022, r.answer.recommendations.single().year)
        assertEquals("A tense office mystery.", r.answer.recommendations.single().reason)
    }

    @Test fun refusalAndBadJsonKeepUsageForSettle() {
        server.enqueue(MockResponse.Builder().code(200).body(message("no", stop = "refusal")).build())
        val refusal = ask("x") as ClaudeReply.Failed
        assertEquals(AppError.BadResponse(Backend.ANTHROPIC), refusal.error)
        assertEquals(1450L, refusal.usage!!.inputTokens)

        server.enqueue(MockResponse.Builder().code(200).body(message("not json at all")).build())
        val bad = ask("x") as ClaudeReply.Failed
        assertEquals(AppError.BadResponse(Backend.ANTHROPIC), bad.error)
        assertEquals(320L, bad.usage!!.outputTokens)
    }

    @Test fun unauthorizedMarksKeyRejected() {
        server.enqueue(MockResponse.Builder().code(401).body("""{"type":"error"}""").build())
        val r = ask("x") as ClaudeReply.Failed
        assertEquals(AppError.KeyRejected(Backend.ANTHROPIC), r.error)
        assertTrue(r.maybeReachedServer)
        assertNull(r.usage)
        assertTrue(keys.state(KeyKind.ANTHROPIC).value is KeyState.Rejected)
    }

    @Test fun overloadedIsServiceDown() {
        server.enqueue(MockResponse.Builder().code(529).body("").build())
        assertEquals(AppError.ServiceDown(Backend.ANTHROPIC), (ask("x") as ClaudeReply.Failed).error)
    }

    @Test fun missingKeyIsNotSent() {
        val c = ClaudeClient(Http.client(), FakeKeys(), server.url("/v1/messages").toString(), FixedRegion("RS"))
        val r = runBlocking { c.ask("x", ClaudeModels.HAIKU) } as ClaudeReply.Failed
        assertEquals(AppError.KeyMissing(Backend.ANTHROPIC), r.error)
        assertFalse(r.maybeReachedServer)
        assertEquals(0, server.requestCount)
    }
}
