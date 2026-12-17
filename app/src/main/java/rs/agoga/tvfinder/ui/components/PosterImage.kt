package rs.agoga.tvfinder.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.crossfade
import kotlinx.coroutines.delay
import rs.agoga.tvfinder.domain.model.TmdbImages
import rs.agoga.tvfinder.ui.theme.AppMotion

/**
 * Jedino mesto gde slike sa TMDB-a postaju slika (Coil 3.6.3, #065; image.tmdb.org, AD-14).
 * Plakat w342 dolazi fade-om 250 ms (DESIGN.md motion v2). Bez putanje: null, pa PosterCard prikazuje površinu sa nazivom.
 */
@Composable
fun posterPainter(posterPath: String?): Painter? {
    val url = TmdbImages.poster(posterPath) ?: return null
    val context = LocalContext.current
    val request = remember(url) { ImageRequest.Builder(context).data(url).crossfade(AppMotion.POSTER_FADE_MS).build() }
    return rememberAsyncImagePainter(request)
}

/** Logo usluge sa TMDB-a (image.tmdb.org w92, #200); u repou nema fajlova sa logoima. */
@Composable
fun logoPainter(logoPath: String?): Painter? {
    val url = TmdbImages.logo(logoPath) ?: return null
    return rememberAsyncImagePainter(url)
}

/**
 * Slika naslova (backdrop, DESIGN.md Imagery v2). [url] je cilj (fokusirani naslov); slika se menja tek kad cilj
 * stoji [AppMotion.SETTLE_MS] (brzo listanje ne pokreće učitavanja: svaki novi cilj otkazuje prethodno čekanje) i
 * tek kad je nova slika učitana u Coil keš; onda prelazi crossfade-om 350 ms. Dok se nova učitava, ostaje stara.
 * Dekodira se u originalnoj veličini TMDB fajla (najviše w1280), pa prikaz pogađa memorijski keš Coil-a.
 */
@Composable
fun BackdropImage(url: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(url) {
        if (url == shown) return@LaunchedEffect
        delay(AppMotion.SETTLE_MS)
        if (url == null) {
            shown = null
            return@LaunchedEffect
        }
        val result = SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(url).build())
        if (result is SuccessResult) shown = url
    }
    Crossfade(targetState = shown, animationSpec = AppMotion.backdrop(), label = "backdrop", modifier = modifier) { current ->
        if (current != null) {
            AsyncImage(model = current, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}
