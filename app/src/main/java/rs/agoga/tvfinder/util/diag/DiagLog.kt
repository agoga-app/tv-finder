package rs.agoga.tvfinder.util.diag

import android.util.Log
import rs.agoga.tvfinder.BuildConfig

/**
 * Jedino mesto za dijagnostičko logovanje (priča 5.7, test-plan §12.2). Pouka pilota: bez privremenog loga
 * (TVF-PLAN, #216) Wikidata 403 ne bi bio nađen (#218), ali takav log u javnoj aplikaciji ne sme da ostane uključen.
 *
 * Pravila:
 * 1. Zastavica je podrazumevano isključena i važi samo za ovaj proces (ne pamti se). Uključiti se može samo u
 *    debug buildu ([BuildConfig.DEBUG]); u release buildu [setEnabled] ništa ne radi. Promena tog pravila je
 *    Bobyjeva odluka u dnevniku.
 * 2. Jedan tag po temi ([Topic]); `logcat -s TVF-NET` i sl. Tagovi „TVF-…“ postoje samo u ovom fajlu
 *    (DiagLogContractTest obara build inače).
 * 3. Poruka se gradi lenjo (lambda), tek kad je zastavica uključena, i prolazi kroz [scrub]: duži nizovi znakova
 *    koji liče na ključ ili token, vrednost posle „Bearer“, `Authorization` i `x-api-key` i QR token se skrivaju.
 *    Pozivalac ipak nikad ne sme da prosledi ključ, zaglavlje, telo zahteva ni tekst upita sa telefona.
 * 4. Release ionako uklanja Log.v/d/i (proguard-rules.pro), a checkReleaseDexLogging to proverava u APK-u.
 */
object DiagLog {
    /** Jedan tag po temi. Nova tema = nova stavka ovde, nikad tag u drugom fajlu. */
    enum class Topic(val tag: String) {
        /** Plan pokretanja i pritisak na dugme usluge (nekadašnji TVF-PLAN, 0.5–0.7). */
        PLAN("TVF-PLAN"),

        /** Mreža: HTTP kod, klasa izuzetka, trajanje; do 200 znakova tela odgovora javnog servisa. */
        NET("TVF-NET"),

        /** Samoprovera (priča 5.5): ishodi bez ključa. */
        SELF("TVF-SELF"),

        /** „Type on phone“: port i razlog zaustavljanja, nikad URL, token ni upit. */
        PHONE("TVF-PHONE"),

        /** Splash: merenja (npr. „talas: N ms“). */
        SPLASH("TVF-SPLASH"),
    }

    private val gate = DiagGate(debugBuild = BuildConfig.DEBUG)

    /** Da li ovaj build uopšte sme da uključi dijagnostiku (samo debug). */
    val available: Boolean get() = gate.available

    val enabled: Boolean get() = gate.enabled

    fun setEnabled(on: Boolean) = gate.setEnabled(on)

    /** Za JVM test: kuda ide red (na uređaju Log.i). */
    @Volatile
    internal var sink: (tag: String, message: String) -> Unit = { tag, message -> Log.i(tag, message) }

    /** Ništa ne radi dok je zastavica isključena; [message] se tada ni ne računa. */
    fun log(topic: Topic, message: () -> String) {
        if (!gate.enabled) return
        sink(topic.tag, scrub(message()))
    }

    /** Najduža poruka koja ide u log (§12.2: do 200 znakova tela odgovora, plus kontekst). */
    const val MAX_LENGTH = 300

    private const val HIDDEN = "[skriveno]"
    private val SECRET_HEADER = Regex("""(?i)\b(authorization|x-api-key|api-key)\b\s*[:=]\s*(?:bearer\s+)?\S+""")
    private val BEARER = Regex("""(?i)\bbearer\s+\S+""")

    /** Nizovi od 20+ znakova iz skupa ključeva/tokena (JWT delovi, Anthropic ključ, base64, QR token od 32 heksa). */
    private val LONG_TOKEN = Regex("""[A-Za-z0-9_+=.\-]{20,}""")
    private val UUID = Regex("""^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$""")

    /** Čisti poruku pre loga; UUID (npr. Max ID) ostaje jer je javni ID naslova (§12.2 dozvoljava ID naslova). */
    fun scrub(message: String): String {
        val cleaned = message
            .replace(SECRET_HEADER) { "${it.groupValues[1]}: $HIDDEN" }
            .replace(BEARER, "Bearer $HIDDEN")
            .replace(LONG_TOKEN) { m -> if (UUID.matches(m.value)) m.value else HIDDEN }
        return if (cleaned.length <= MAX_LENGTH) cleaned else cleaned.take(MAX_LENGTH) + "…"
    }
}

/** Čista logika zastavice, pod JVM testom: u release buildu ([debugBuild] false) ne može da se uključi. */
class DiagGate(debugBuild: Boolean) {
    val available: Boolean = debugBuild

    @Volatile
    var enabled: Boolean = false
        private set

    fun setEnabled(on: Boolean) {
        enabled = on && available
    }
}
