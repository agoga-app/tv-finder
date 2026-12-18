package rs.agoga.tvfinder.data.claude

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.net.await
import rs.agoga.tvfinder.data.net.httpError
import rs.agoga.tvfinder.data.net.ioError
import rs.agoga.tvfinder.data.net.neverSent
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.model.ClaudeIntent
import rs.agoga.tvfinder.domain.model.ClaudeRecommendation
import rs.agoga.tvfinder.domain.model.ClaudeSearchQuery
import rs.agoga.tvfinder.domain.model.ClaudeUsage
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyShape
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Query
import rs.agoga.tvfinder.domain.port.ClaudePingPort
import rs.agoga.tvfinder.domain.port.ClaudeReply
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.port.RegionPort
import rs.agoga.tvfinder.domain.port.SimilarPort
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Claude Messages API (AD-2): jedan POST po upitu, strukturisan JSON (output_config.format json_schema),
 * effort low, bez thinking/temperature/prefill/fallbacks. Rok 12 s drži QueryRouter; ovde je i callTimeout.
 * Ključ i zaglavlja se nikad ne loguju.
 */
class ClaudeClient(
    http: OkHttpClient,
    private val keys: KeyStorePort,
    private val url: String,
    private val region: RegionPort,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : RecommendationPort, ClaudePingPort, SimilarPort {
    private val http = http.newBuilder().callTimeout(DEADLINE_S, TimeUnit.SECONDS).build()

    override suspend fun ask(query: String, model: String): ClaudeReply =
        send(requestBody(query.trim().take(Query.MAX_LENGTH), model, region.region.code), ::parseResponse)

    /**
     * Priča 2.8 „Slično i dostupno“: isti poziv i ista šema kao [ask], drugi sistemski prompt; do [SIMILAR_MAX]
     * predloga (aplikacija posle zadržava samo one koji se gledaju u regionu). Zove se samo kroz GuardedClaude.similar.
     */
    override suspend fun similar(seed: String, model: String): ClaudeReply =
        send(similarBody(seed, model, region.region.code)) { parseResponse(it, SIMILAR_MAX) }

    /**
     * 5.6 (priča 2.3): provera ključa najmanjim zahtevom (jedna reč, [PING_MAX_TOKENS], effort low, bez sistemskog
     * prompta i šeme). Bilo koji 2xx sa `usage` znači da ključ radi; stop_reason (npr. max_tokens) se ne gleda.
     * Zove se samo kroz GuardedClaude.checkKey (SpendGuard).
     */
    override suspend fun ping(model: String): ClaudeReply = send(pingBody(model), ::parsePing)

    private suspend fun send(body: JsonObject, parse: (String) -> ClaudeReply): ClaudeReply {
        val key = keys.read(KeyKind.ANTHROPIC)
            ?: return ClaudeReply.Failed(AppError.KeyMissing(Backend.ANTHROPIC), null, maybeReachedServer = false)
        // M1 (pregled 5.1, #250): ključ sa nedozvoljenim znakom se ne šalje. OkHttp bi za takvo zaglavlje bacio
        // IllegalArgumentException sa CELIM ključem u poruci; zato i provera ovde i pravljenje zahteva u try.
        // Poruka izuzetka se nikad ne koristi; zahtev nije poslat, pa maybeReachedServer = false (release, bez troška).
        if (!KeyShape.charsetOk(key)) return rejectedLocally()
        val request = try {
            Request.Builder().url(url)
                .header("x-api-key", key)
                .header("anthropic-version", ANTHROPIC_VERSION)
                .header("content-type", "application/json")
                .post(body.toString().toRequestBody(JSON))
                .build()
        } catch (_: IllegalArgumentException) {
            return rejectedLocally()
        }
        return withContext(io) {
            try {
                http.newCall(request).await().use { resp ->
                    val text = resp.body.string()
                    if (!resp.isSuccessful) {
                        if (resp.code == 401 || resp.code == 403) keys.markRejected(KeyKind.ANTHROPIC)
                        ClaudeReply.Failed(httpError(resp.code, Backend.ANTHROPIC), null, maybeReachedServer = true)
                    } else {
                        parse(text)
                    }
                }
            } catch (e: IOException) {
                ClaudeReply.Failed(ioError(e, Backend.ANTHROPIC), null, maybeReachedServer = !neverSent(e))
            }
        }
    }

    private suspend fun rejectedLocally(): ClaudeReply {
        keys.markRejected(KeyKind.ANTHROPIC)
        return ClaudeReply.Failed(AppError.KeyRejected(Backend.ANTHROPIC), null, maybeReachedServer = false)
    }

    companion object {
        const val ANTHROPIC_VERSION = "2023-06-01"
        const val MAX_TOKENS = 2048
        const val DEADLINE_S = 12L
        const val PING_MAX_TOKENS = 16
        const val PING_TEXT = "ping"

        /** Najviše predloga koje „Slično“ prihvata od Claude-a (prompt traži 10–12, prikaz najviše 8). */
        const val SIMILAR_MAX = 12

        /** Telo zahteva za „Slično“ (priča 2.8): [ClaudePrompt.similarSystem] + ista šema kao upit. */
        fun similarBody(seed: String, model: String, regionCode: String): JsonObject =
            body(seed, model, ClaudePrompt.similarSystem(regionCode))

        /** Prazan odgovor za uspešnu proveru ključa (ping nema predloge). */
        val PING_OK = ClaudeAnswer(ClaudeIntent.UNCLEAR, emptyList(), emptyList())

        fun pingBody(model: String): JsonObject = buildJsonObject {
            put("model", model)
            put("max_tokens", PING_MAX_TOKENS)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    put("content", PING_TEXT)
                }
            }
            putJsonObject("output_config") { put("effort", "low") }
        }

        /** 2xx odgovor na ping: ključ radi; trošak iz `usage`. Bez `usage` -> BadResponse (cela rezervacija). */
        fun parsePing(body: String): ClaudeReply {
            val root = try {
                Http.json.parseToJsonElement(body) as? JsonObject
            } catch (_: Exception) {
                null
            }
            val usage = usageOf(root) ?: return ClaudeReply.Failed(BAD, null, maybeReachedServer = true)
            return ClaudeReply.Answered(PING_OK, usage)
        }

        private fun usageOf(root: JsonObject?): ClaudeUsage? = (root?.get("usage") as? JsonObject)?.let { u ->
            val input = listOf("input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens")
                .sumOf { u.long(it) ?: 0L }
            ClaudeUsage(model = root.str("model") ?: "", inputTokens = input, outputTokens = u.long("output_tokens") ?: 0L)
        }
        /** Obični upit: 3–6 predloga (prompt). */
        const val MAX_RECOMMENDATIONS = 6
        private val JSON = "application/json".toMediaType()
        private val BAD = AppError.BadResponse(Backend.ANTHROPIC)

        fun requestBody(query: String, model: String, regionCode: String): JsonObject =
            body(query, model, ClaudePrompt.system(regionCode))

        private fun body(content: String, model: String, system: String): JsonObject = buildJsonObject {
            put("model", model)
            put("max_tokens", MAX_TOKENS)
            put("system", system)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    put("content", content)
                }
            }
            putJsonObject("output_config") {
                put("effort", "low")
                putJsonObject("format") {
                    put("type", "json_schema")
                    put("schema", ClaudePrompt.schema)
                }
            }
        }

        /** Odgovor Messages API-ja -> ClaudeReply; sve što ne valja je BadResponse sa usage ako postoji. */
        fun parseResponse(body: String, maxRecommendations: Int = MAX_RECOMMENDATIONS): ClaudeReply {
            val root = try {
                Http.json.parseToJsonElement(body) as? JsonObject
            } catch (_: Exception) {
                null
            } ?: return ClaudeReply.Failed(BAD, null, maybeReachedServer = true)

            val usage = usageOf(root)
            if (usage == null) return ClaudeReply.Failed(BAD, null, maybeReachedServer = true)
            if (root.str("stop_reason") != "end_turn") return ClaudeReply.Failed(BAD, usage, maybeReachedServer = true)

            val text = (root["content"] as? JsonArray).orEmpty()
                .filterIsInstance<JsonObject>()
                .filter { it.str("type") == "text" }
                .joinToString("") { it.str("text").orEmpty() }
            val answer = parseAnswer(text, maxRecommendations) ?: return ClaudeReply.Failed(BAD, usage, maybeReachedServer = true)
            return ClaudeReply.Answered(answer, usage)
        }

        /** Tekst sa JSON objektom po šemi -> ClaudeAnswer; odbrambeno (višak teksta oko objekta, prazna polja). */
        fun parseAnswer(text: String, maxRecommendations: Int = MAX_RECOMMENDATIONS): ClaudeAnswer? {
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            val obj = try {
                Http.json.parseToJsonElement(text.substring(start, end + 1)) as? JsonObject
            } catch (_: Exception) {
                null
            } ?: return null
            val intent = when (obj.str("intent")) {
                "title" -> ClaudeIntent.TITLE
                "recommend" -> ClaudeIntent.RECOMMEND
                "unclear" -> ClaudeIntent.UNCLEAR
                else -> return null
            }
            val queries = obj.objects("search_queries").mapNotNull { q ->
                val s = q.str("query")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                ClaudeSearchQuery(s.take(Query.MAX_LENGTH), MediaType.fromTmdb(q.str("media_type")), q.int("year"))
            }.take(3)
            val recs = obj.objects("recommendations").mapNotNull { r ->
                val title = r.str("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val type = MediaType.fromTmdb(r.str("media_type")) ?: return@mapNotNull null
                ClaudeRecommendation(
                    title = title,
                    originalTitle = r.str("original_title")?.trim()?.ifEmpty { null } ?: title,
                    year = r.int("year"),
                    mediaType = type,
                    reason = r.str("reason")?.trim().orEmpty(),
                )
            }.take(maxRecommendations)
            return ClaudeAnswer(intent, queries, recs)
        }

        private fun JsonObject.prim(k: String) = this[k] as? JsonPrimitive
        private fun JsonObject.str(k: String) = prim(k)?.takeIf { it.isString }?.contentOrNull
        private fun JsonObject.int(k: String) = prim(k)?.intOrNull
        private fun JsonObject.long(k: String) = prim(k)?.longOrNull
        private fun JsonObject.objects(k: String): List<JsonObject> =
            (this[k] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
        private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()
    }
}
