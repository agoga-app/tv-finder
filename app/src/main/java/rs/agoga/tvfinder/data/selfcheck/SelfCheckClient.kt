package rs.agoga.tvfinder.data.selfcheck

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import rs.agoga.tvfinder.data.net.await
import rs.agoga.tvfinder.data.wikidata.WikidataClient
import rs.agoga.tvfinder.domain.model.CheckOutcome
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyShape
import rs.agoga.tvfinder.domain.model.SelfCheckReport
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceCheck
import rs.agoga.tvfinder.domain.model.ServiceInfo
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.SelfCheckPort
import rs.agoga.tvfinder.util.diag.DiagLog
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException

/**
 * Samoprovera (priča 5.5). [http] je ISTI deljeni klijent iz AppContainer-a (AD-10), a Wikidata zahtev pravi
 * [WikidataClient.claimsRequest], isti kao kad aplikacija traži Netflix ID: proverava se baš ono što TV šalje
 * (pouka #218: laptop i TV su dobijali različit odgovor). Samoprovera nema svoj klijent ni svoj User-Agent.
 *
 * - TMDB: `GET configuration` sa sačuvanim tokenom (isto zaglavlje kao TmdbClient). Ne menja stanje ključa.
 * - Wikidata: `wbgetclaims` za Friends (Q79784) i P1874; OK samo kad odgovor ima Netflix ID.
 * - Usluge: [installedApps] se ponovo čita, pa se prolazi kroz ceo [catalog] (bez nabrajanja usluga u kodu).
 * Claude se ne zove (trošak). U rezultat idu samo OK, HTTP kod ili razlog; telo se čita samo za Wikidata ID.
 */
class SelfCheckClient(
    private val http: OkHttpClient,
    private val keys: KeyStorePort,
    tmdbBaseUrl: String,
    private val wikidataApiUrl: String,
    private val installedApps: InstalledAppsPort,
    private val catalog: () -> List<ServiceInfo> = { ServiceCatalog.all },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : SelfCheckPort {
    private val tmdbConfiguration = tmdbBaseUrl.toHttpUrl().newBuilder().addPathSegments("configuration").build()

    override suspend fun run(): SelfCheckReport = coroutineScope {
        val tmdb = async { tmdb() }
        val wikidata = async { wikidata() }
        installedApps.refresh()
        val installed = installedApps.installed.value
        val services = catalog().map { ServiceCheck(it, it.id in installed) }
        SelfCheckReport(tmdb.await(), wikidata.await(), services).also { report ->
            DiagLog.log(DiagLog.Topic.SELF) {
                "tmdb=${report.tmdb} wikidata=${report.wikidata} usluge=" +
                    report.services.joinToString { "${it.service.displayName}:${if (it.installed) "da" else "ne"}" }
            }
        }
    }

    private suspend fun tmdb(): CheckOutcome {
        val token = keys.read(KeyKind.TMDB) ?: return CheckOutcome.NoKey
        if (!KeyShape.charsetOk(token)) return CheckOutcome.KeyUnusable
        val request = try {
            Request.Builder().url(tmdbConfiguration)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
        } catch (_: IllegalArgumentException) {
            return CheckOutcome.KeyUnusable
        }
        return call(request) { CheckOutcome.Ok }
    }

    private suspend fun wikidata(): CheckOutcome {
        val request = WikidataClient.claimsRequest(wikidataApiUrl, KNOWN_TITLE, WikidataClient.NETFLIX_PROPERTY)
        return call(request) { resp ->
            if (WikidataClient.parse(resp.body.string()) != null) CheckOutcome.Ok else CheckOutcome.Unexpected
        }
    }

    private suspend fun call(request: Request, onSuccess: (Response) -> CheckOutcome): CheckOutcome = withContext(io) {
        try {
            http.newCall(request).await().use { resp ->
                if (resp.isSuccessful) onSuccess(resp) else CheckOutcome.Http(resp.code)
            }
        } catch (e: IOException) {
            outcomeOf(e)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // M2 (pregled 0.12): bilo koji drugi izuzetak je „Unexpected answer“, nikad pad ni poruka izuzetka.
            CheckOutcome.Unexpected
        }
    }

    companion object {
        /** Friends: TMDB vraća Q79784, a Wikidata P1874 ima Netflix ID (#218, #221). */
        const val KNOWN_TITLE = "Q79784"

        /** Poruka izuzetka se ne koristi (može da nosi URL). */
        fun outcomeOf(e: IOException): CheckOutcome = when (e) {
            is UnknownHostException, is ConnectException, is NoRouteToHostException -> CheckOutcome.NoNetwork
            is InterruptedIOException -> CheckOutcome.Timeout
            else -> CheckOutcome.NoNetwork
        }
    }
}
