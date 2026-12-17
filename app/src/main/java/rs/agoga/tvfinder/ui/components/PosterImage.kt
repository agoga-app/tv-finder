package rs.agoga.tvfinder.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import coil3.compose.rememberAsyncImagePainter
import rs.agoga.tvfinder.domain.model.TmdbImages

/**
 * Jedino mesto gde plakat sa TMDB-a postaje slika (Coil 3.6.3, #065; image.tmdb.org w342, AD-14).
 * Bez putanje: null, pa PosterCard prikazuje površinu sa nazivom (DESIGN.md).
 */
@Composable
fun posterPainter(posterPath: String?): Painter? {
    val url = TmdbImages.poster(posterPath) ?: return null
    return rememberAsyncImagePainter(url)
}
