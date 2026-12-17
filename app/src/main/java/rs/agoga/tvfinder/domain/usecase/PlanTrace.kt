package rs.agoga.tvfinder.domain.usecase

/**
 * PRIVREMENO (0.5-pilot, dijagnostika: „Watch on Netflix“ za Friends otvara početni ekran na TV-u).
 * Koraci od TMDB detalja do namere idu u logcat pod tagom TVF-PLAN (AppContainer postavlja [sink]).
 * Nikad ključevi, zaglavlja ni URL-ovi sa ključem: samo TMDB tip i ID, Q-ID, HTTP status, klasa izuzetka, tip plana.
 * Na JVM testovima [sink] je null, pa se ništa ne ispisuje. Briše se kad se uzrok nađe.
 */
object PlanTrace {
    @Volatile
    var sink: ((String) -> Unit)? = null

    fun log(message: String) {
        sink?.invoke(message)
    }
}
