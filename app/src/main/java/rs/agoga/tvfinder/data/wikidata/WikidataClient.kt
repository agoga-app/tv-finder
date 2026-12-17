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
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import java.util.concurrent.ConcurrentHashMap

/**
 * Netflix ID iz Wikidata P1874 preko `wbgetclaims` na www.wikidata.org (AD-7, ODLUKE §6).
 * Bez ključa; opšti User-Agent; keš u memoriji po Q. Svaka greška je null (nikad na ekran).
 */
class WikidataClient(
    private val http: OkHttpClient,
    private val apiUrl: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : NetflixIdPort {
    private val cache = ConcurrentHashMap<String, String>()
    private val none = "" // keširan „nema ID-ja“

    override suspend fun netflixId(wikidataId: String): String? {
        if (!Q_ID.matches(wikidataId)) return null
        cache[wikidataId]?.let { return it.ifEmpty { null } }
        val url = apiUrl.toHttpUrl().newBuilder()
            .addQueryParameter("action", "wbgetclaims")
            .addQueryParameter("entity", wikidataId)
            .addQueryParameter("property", NETFLIX_PROPERTY)
            .addQueryParameter("format", "json")
            .build()
        val request = Request.Builder().url(url).header("User-Agent", Http.USER_AGENT).build()
        val id = withContext(io) {
            try {
                http.newCall(request).await().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    parse(resp.body.string()) ?: none
                }
            } catch (_: java.io.IOException) {
                null
            }
        } ?: return null
        cache[wikidataId] = id
        return id.ifEmpty { null }
    }

    companion object {
        const val NETFLIX_PROPERTY = "P1874"
        private val Q_ID = Regex("^Q[0-9]+$")
        private val NETFLIX_ID = Regex("^[0-9]{3,12}$")

        /** Prvi P1874 string vrednosti koji je čist broj; inače null. */
        fun parse(body: String): String? = try {
            val root = Http.json.parseToJsonElement(body).jsonObject
            (root["claims"] as? JsonObject)?.get(NETFLIX_PROPERTY)?.jsonArray
                ?.firstNotNullOfOrNull { claim ->
                    claim.jsonObject["mainsnak"]?.jsonObject?.get("datavalue")?.jsonObject
                        ?.get("value")?.jsonPrimitive?.content?.takeIf { NETFLIX_ID.matches(it) }
                }
        } catch (_: Exception) {
            null
        }
    }
}
