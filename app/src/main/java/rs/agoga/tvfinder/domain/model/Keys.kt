package rs.agoga.tvfinder.domain.model

/** Koji ključ (AD-1). */
enum class KeyKind(val backend: Backend) {
    /** TMDB v4 API Read Access Token (Bearer). */
    TMDB(Backend.TMDB),

    /** Anthropic API ključ (x-api-key). */
    ANTHROPIC(Backend.ANTHROPIC),
}

/** Stanje ključa; jedini vlasnik je KeyStorePort (AD-1). UI prikazuje najviše [Saved.last4]. */
sealed interface KeyState {
    data object Missing : KeyState
    data class Saved(val last4: String) : KeyState
    data class Rejected(val last4: String) : KeyState
}
