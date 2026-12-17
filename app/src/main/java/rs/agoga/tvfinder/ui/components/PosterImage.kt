package rs.agoga.tvfinder.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter

/**
 * Jedino mesto gde plakat sa TMDB-a postaje slika (image.tmdb.org, w342, AD-14).
 * Prototip: Coil (coil-compose, coil-network-okhttp 3.6.3) čeka Bobyjevo DA (#189). Do tada nema slike,
 * pa PosterCard prikazuje površinu sa nazivom, kako DESIGN.md predviđa za naslov bez plakata.
 */
@Composable
fun posterPainter(posterPath: String?): Painter? {
    if (posterPath.isNullOrBlank()) return null
    return null
}

/** Adresa plakata za TMDB putanju (npr. "/abc.jpg"). */
fun posterUrl(posterPath: String): String = "https://image.tmdb.org/t/p/w342$posterPath"
