package rs.agoga.tvfinder.data.net

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import rs.agoga.tvfinder.BuildConfig
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttp
import okhttp3.OkHttpClient
import okhttp3.Response
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.Backend
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Jedan deljeni OkHttpClient (AD-10): povezivanje 5 s, čitanje 15 s. Bez interceptora koji loguju. */
object Http {
    fun client(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** kotlinx.serialization: ignoreUnknownKeys (spine, Konvencije). */
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    /**
     * User-Agent po pravilu Wikimedie (ODLUKE §6): ime alata, verzija i kontakt (javni repo), bez ličnih podataka,
     * pa biblioteka. 0.7-pilot (TVF-PLAN na TV-u): sa starim UA ivica Wikimedie je TV-u vraćala 403 na svaki poziv.
     * N8 (pregled 5.1): verzija aplikacije iz BuildConfig, verzija OkHttp-a iz same biblioteke; ništa ručno upisano.
     */
    val USER_AGENT = "TVFinder/${BuildConfig.VERSION_NAME} (https://github.com/agoga-app/tv-finder) okhttp/${OkHttp.VERSION}"
}

/** Izvršava poziv i otkazuje ga kad se korutina otkaže (CancellationException se ne hvata). */
suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        // N1 (pregled 5.1): odgovor koji stigne baš kad je korutina otkazana se zatvara, da veza ne ostane zauzeta.
        override fun onResponse(call: Call, response: Response) = cont.resume(response) { _, _, _ -> response.close() }
        override fun onFailure(call: Call, e: IOException) {
            if (!cont.isCancelled) cont.resumeWithException(e)
        }
    })
}

/** Tabela iz ODLUKE §3 (AD-10): HTTP status -> AppError. */
fun httpError(code: Int, which: Backend): AppError = when {
    code == 401 || code == 403 -> AppError.KeyRejected(which)
    code == 429 -> AppError.RateLimited(which)
    code >= 500 -> AppError.ServiceDown(which)
    else -> AppError.BadResponse(which)
}

/** Mrežna greška -> AppError. Poruka izuzetka se ne koristi (može da nosi URL). */
fun ioError(e: IOException, which: Backend): AppError = when (e) {
    is UnknownHostException, is ConnectException, is NoRouteToHostException -> AppError.NoNetwork
    is InterruptedIOException -> AppError.Timeout(which)
    else -> AppError.NoNetwork
}

/** Da li je zahtev dokazano ostao kod nas (DNS, odbijena veza) — tada SpendGuard radi release (AD-4). */
fun neverSent(e: IOException): Boolean =
    e is UnknownHostException || e is ConnectException || e is NoRouteToHostException
