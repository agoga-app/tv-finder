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
import rs.agoga.tvfinder.domain.port.AppleIdPort
import rs.agoga.tvfinder.domain.port.MaxIdPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import java.util.concurrent.ConcurrentHashMap

/**
 * Netflix ID iz Wikidata P1874 preko `wbgetclaims` na www.wikidata.org (AD-7, ODLUKE §6).
 * Uz to i Max ID iz P8298 (#200, item 6; Max naslov na TV-u #223) („HBO Max ID“, formatter https://play.max.com/$1)
 * i Apple TV ID iz P9751 (serija) ili P9586 (film) (prosirenje-usluga.md §2.2).
 * Bez ključa; opšti User-Agent; keš u memoriji po (Q, svojstvo). Svaka greška je null (nikad na ekran).
 */
class WikidataClient(
    private val http: OkHttpClient,
    private val apiUrl: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : NetflixIdPort, MaxIdPort, AppleIdPort {
    private val cache = ConcurrentHashMap<String, String>()
    private val none = "" // keširan „nema ID-ja“

    override suspend fun netflixId(wikidataId: String): String? = claim(wikidataId, NETFLIX_PROPERTY, ::parse)

    override suspend fun maxId(wikidataId: String): String? = claim(wikidataId, MAX_PROPERTY, ::parseMax)

    override suspend fun appleId(wikidataId: String, series: Boolean): String? =
        if (series) claim(wikidataId, APPLE_SHOW_PROPERTY, ::parseAppleShow) else claim(wikidataId, APPLE_MOVIE_PROPERTY, ::parseAppleMovie)

    private suspend fun claim(wikidataId: String, property: String, parser: (String) -> String?): String? {
        if (!Q_ID.matches(wikidataId)) return null
        val key = "$wikidataId/$property"
        cache[key]?.let { return it.ifEmpty { null } }
        val request = claimsRequest(apiUrl, wikidataId, property)
        val id = withContext(io) {
            try {
                http.newCall(request).await().use { resp ->
                    if (!resp.isSuccessful) {
                        // Greška se nikad ne kešira kao „nema ID-ja“: sledeći pritisak pita ponovo.
                        return@use null
                    }
                    parser(resp.body.string()) ?: none
                }
            } catch (_: java.io.IOException) {
                null
            }
        } ?: return null
        cache[key] = id
        return id.ifEmpty { null }
    }

    companion object {
        const val NETFLIX_PROPERTY = "P1874"
        const val MAX_PROPERTY = "P8298"
        const val APPLE_SHOW_PROPERTY = "P9751"
        const val APPLE_MOVIE_PROPERTY = "P9586"

        /** Apple TV ID (P9586 regex na Wikidata, isti oblik i za P9751): `umc.cmc.` + 22–25 malih slova i cifara. */
        private val APPLE_ID = Regex("^umc\\.cmc\\.[a-z0-9]{22,25}$")
        private val Q_ID = Regex("^Q[0-9]+$")
        private val NETFLIX_ID = Regex("^[0-9]{3,12}$")

        /**
         * Jedini oblik `wbgetclaims` zahteva u aplikaciji; koristi ga i samoprovera (priča 5.5), pa TV proverava baš
         * ono što aplikacija šalje. Api-User-Agent: Wikimedia ga čita i kad posrednik promeni User-Agent.
         */
        fun claimsRequest(apiUrl: String, wikidataId: String, property: String): Request {
            val url = apiUrl.toHttpUrl().newBuilder()
                .addQueryParameter("action", "wbgetclaims")
                .addQueryParameter("entity", wikidataId)
                .addQueryParameter("property", property)
                .addQueryParameter("format", "json")
                .build()
            return Request.Builder().url(url)
                .header("User-Agent", Http.USER_AGENT)
                .header("Api-User-Agent", Http.USER_AGENT)
                .build()
        }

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

        /** P9751 (serija): prvi ID tačno oblika `umc.cmc.…`; sve ostalo se odbacuje (vrednost ide u VIEW nameru). */
        fun parseAppleShow(body: String): String? = values(body, APPLE_SHOW_PROPERTY).firstOrNull { APPLE_ID.matches(it) }

        /** P9586 (film): isto pravilo kao [parseAppleShow]. */
        fun parseAppleMovie(body: String): String? = values(body, APPLE_MOVIE_PROPERTY).firstOrNull { APPLE_ID.matches(it) }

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
