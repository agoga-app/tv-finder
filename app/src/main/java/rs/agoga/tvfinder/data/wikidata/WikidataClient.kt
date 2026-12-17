package rs.agoga.tvfinder.data.wikidata

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.net.await
import rs.agoga.tvfinder.domain.port.MaxIdPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import rs.agoga.tvfinder.domain.usecase.PlanTrace
import java.util.concurrent.ConcurrentHashMap

/**
 * Netflix ID iz Wikidata P1874 preko `wbgetclaims` na www.wikidata.org (AD-7, ODLUKE §6).
 * PROTOTIP (#200, item 6): i Max ID iz P8298 („HBO Max ID“, formatter https://play.max.com/$1).
 * Bez ključa; opšti User-Agent; keš u memoriji po (Q, svojstvo). Svaka greška je null (nikad na ekran).
 */
class WikidataClient(
    private val http: OkHttpClient,
    private val apiUrl: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : NetflixIdPort, MaxIdPort {
    private val cache = ConcurrentHashMap<String, String>()
    private val none = "" // keširan „nema ID-ja“

    override suspend fun netflixId(wikidataId: String): String? = claim(wikidataId, NETFLIX_PROPERTY, ::parse)

    override suspend fun maxId(wikidataId: String): String? = claim(wikidataId, MAX_PROPERTY, ::parseMax)

    private suspend fun claim(wikidataId: String, property: String, parser: (String) -> String?): String? {
        if (!Q_ID.matches(wikidataId)) {
            PlanTrace.log("wikidata $property: Q-ID nije ispravan")
            return null
        }
        val key = "$wikidataId/$property"
        cache[key]?.let {
            PlanTrace.log("wikidata $wikidataId $property: iz keša, ID ${if (it.isEmpty()) "nema" else "ima"}")
            return it.ifEmpty { null }
        }
        PlanTrace.log("wikidata $wikidataId $property: zahtev")
        val url = apiUrl.toHttpUrl().newBuilder()
            .addQueryParameter("action", "wbgetclaims")
            .addQueryParameter("entity", wikidataId)
            .addQueryParameter("property", property)
            .addQueryParameter("format", "json")
            .build()
        // Api-User-Agent: Wikimedia ga čita i kad posrednik promeni User-Agent (pravilo Wikimedie).
        val request = Request.Builder().url(url)
            .header("User-Agent", Http.USER_AGENT)
            .header("Api-User-Agent", Http.USER_AGENT)
            .build()
        val id = withContext(io) {
            try {
                http.newCall(request).await().use { resp ->
                    PlanTrace.log("wikidata $wikidataId $property: HTTP ${resp.code}")
                    if (!resp.isSuccessful) {
                        // PRIVREMENO (TVF-PLAN): telo odbijanja Wikimedie kaže razlog; nema tajni (zahtev nema ključ).
                        val reason = runCatching { resp.peekBody(LOG_BODY_BYTES).string() }.getOrDefault("")
                            .replace(Regex("\\s+"), " ").take(200)
                        PlanTrace.log("wikidata $wikidataId $property: telo: $reason")
                        // Greška se nikad ne kešira kao „nema ID-ja“: sledeći pritisak pita ponovo.
                        return@use null
                    }
                    val parsed = parser(resp.body.string())
                    PlanTrace.log("wikidata $wikidataId $property: ID ${if (parsed == null) "nije nađen" else "nađen"}")
                    parsed ?: none
                }
            } catch (e: java.io.IOException) {
                PlanTrace.log("wikidata $wikidataId $property: mreža ${e.javaClass.name}")
                null
            } catch (e: RuntimeException) {
                PlanTrace.log("wikidata $wikidataId $property: izuzetak ${e.javaClass.name}")
                throw e
            }
        } ?: return null
        cache[key] = id
        return id.ifEmpty { null }
    }

    companion object {
        const val NETFLIX_PROPERTY = "P1874"
        const val MAX_PROPERTY = "P8298"
        private const val LOG_BODY_BYTES = 2_048L
        private val Q_ID = Regex("^Q[0-9]+$")
        private val NETFLIX_ID = Regex("^[0-9]{3,12}$")

        /** Današnji oblik Max ID-ja: "movie/<uuid>" ili "show/<uuid>" (npr. Q61117344). */
        private val MAX_ID_NEW = Regex("^(movie|show)/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

        /** Stari HBO Max oblik: "feature/urn:hbo:feature:<id>" ili "series/urn:hbo:series:<id>" (npr. Q23572). */
        private val MAX_ID_OLD = Regex("^(feature|series)/urn:hbo:(feature|series):[A-Za-z0-9_-]{5,40}$")

        /** Prvi P1874 string vrednosti koji je čist broj; inače null. */
        fun parse(body: String): String? = values(body, NETFLIX_PROPERTY).firstOrNull { NETFLIX_ID.matches(it) }

        /** P8298: prednost ima novi oblik (movie/show + uuid), pa stari urn oblik; ostalo se odbacuje. */
        fun parseMax(body: String): String? {
            val all = values(body, MAX_PROPERTY)
            return all.firstOrNull { MAX_ID_NEW.matches(it) } ?: all.firstOrNull { MAX_ID_OLD.matches(it) }
        }

        private fun values(body: String, property: String): List<String> = try {
            val root = Http.json.parseToJsonElement(body).jsonObject
            (root["claims"] as? JsonObject)?.get(property)?.jsonArray
                ?.mapNotNull { claim ->
                    claim.jsonObject["mainsnak"]?.jsonObject?.get("datavalue")?.jsonObject
                        ?.get("value")?.jsonPrimitive?.content
                }.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
