package rs.agoga.tvfinder.domain.model

/** Koji spoljašnji servis (za poruke o grešci i za ključeve). */
enum class Backend { TMDB, ANTHROPIC, WIKIDATA }

/** Jedan rečnik grešaka (AD-10). Nikad ne nosi ključ, zaglavlja ni telo zahteva. */
sealed interface AppError {
    data object NoNetwork : AppError
    data class KeyMissing(val which: Backend) : AppError
    data class KeyRejected(val which: Backend) : AppError
    data class RateLimited(val which: Backend) : AppError
    data class ServiceDown(val which: Backend) : AppError
    data class BadResponse(val which: Backend) : AppError
    data class Timeout(val which: Backend) : AppError
    data object SpendLimitReached : AppError
    data object LimitOff : AppError
}

/** Rezultat adaptera (AD-10): izuzeci ne izlaze iz adaptera. */
sealed interface AppResult<out T> {
    data class Ok<T>(val value: T) : AppResult<T>
    data class Err(val error: AppError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(f: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Ok -> AppResult.Ok(f(value))
    is AppResult.Err -> this
}

fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Ok)?.value
