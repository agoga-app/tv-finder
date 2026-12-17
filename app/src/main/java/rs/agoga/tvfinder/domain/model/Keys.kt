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

/**
 * Provera oblika ključa pre čuvanja (prototip #200): nalepljen ključ često bude skraćen, a tastatura TV-a
 * zna da napravi veliko prvo slovo. TMDB v4 token je JWT (počinje sa e, y, J; duži od 100 znakova);
 * Anthropic ključ počinje sa „sk-“ pa „ant-“. Prefiksi se ne drže kao jedan string, da ga APK nema kao goli tekst
 * (tools/check-secrets.py --apk traži baš te prefikse). Vrednost se nikad ne loguje ni ne vraća.
 *
 * Skup znakova (Recenzent 5.1 M1, Boby #250): samo [A-Za-z0-9_.-]. Prelom reda iz lepljenja ili ćirilično slovo
 * sa TV tastature bi inače prošli, a OkHttp za nedozvoljen znak u zaglavlju baca izuzetak čija poruka nosi
 * vrednost zaglavlja (x-api-key nije na njegovoj listi osetljivih).
 */
object KeyShape {
    const val TMDB_MIN_LENGTH = 101
    private const val ANTHROPIC_HEAD = "sk-"
    private const val ANTHROPIC_TAIL = "ant-"

    fun looksComplete(kind: KeyKind, value: String): Boolean {
        val v = value.trim()
        if (!v.all(::allowedChar)) return false
        return when (kind) {
            KeyKind.TMDB -> v.length >= TMDB_MIN_LENGTH && v[0] == 'e' && v[1] == 'y' && v[2] == 'J'
            KeyKind.ANTHROPIC -> v.startsWith(ANTHROPIC_HEAD) && v.startsWith(ANTHROPIC_TAIL, ANTHROPIC_HEAD.length) &&
                v.length > ANTHROPIC_HEAD.length + ANTHROPIC_TAIL.length
        }
    }

    /** [A-Za-z0-9_.-]: jedini znakovi koje ključ sme da ima (ASCII, bez razmaka i kontrolnih). */
    fun allowedChar(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '_' || c == '.' || c == '-'

    /** Ceo ključ (posle trim) je od dozvoljenih znakova; adapteri ovo proveravaju pre pravljenja zaglavlja. */
    fun charsetOk(value: String): Boolean = value.isNotEmpty() && value.all(::allowedChar)
}
