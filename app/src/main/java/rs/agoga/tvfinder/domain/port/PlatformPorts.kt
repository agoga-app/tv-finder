package rs.agoga.tvfinder.domain.port

import kotlinx.coroutines.flow.StateFlow
import rs.agoga.tvfinder.domain.model.LaunchOutcome
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.ServiceId

/**
 * Jedini vlasnik „instalirano“ (AD-8): paket iz ServiceCatalog-a postoji i ima leanback ili običnu
 * launch nameru. UI zove [refresh] na svaki onResume i na „Check again“.
 */
interface InstalledAppsPort {
    val installed: StateFlow<Set<ServiceId>>
    fun refresh()
}

/** Pokretanje usluge (AD-7). Nikad ne baca; ishod je uvek jedan od četiri. */
interface LauncherPort {
    fun launch(plan: LaunchPlan): LaunchOutcome
}

/** Netflix ID naslova iz Wikidata P1874 (AD-7), preko `wbgetclaims` na www.wikidata.org. */
interface NetflixIdPort {
    /** [wikidataId] je Q-identifikator iz TMDB external_ids. Null ako nema ili greška (nikad na ekran). */
    suspend fun netflixId(wikidataId: String): String?
}

/**
 * Max ID iz Wikidata P8298 (#200, item 6; na TV-u #223) („HBO Max ID“), npr. "movie/<uuid>" ili "show/<uuid>";
 * vrednost je putanja posle https://play.max.com/ (formatter P1630). Null ako nema ili greška.
 */
interface MaxIdPort {
    suspend fun maxId(wikidataId: String): String?
}

/**
 * Apple TV ID iz Wikidata (prosirenje-usluga.md §2.2): P9751 za seriju, P9586 za film, oblik `umc.cmc.…`.
 * [series] bira svojstvo (TMDB tip naslova), pa je to jedan poziv. Null ako nema ili greška (nikad na ekran).
 */
interface AppleIdPort {
    suspend fun appleId(wikidataId: String, series: Boolean): String?
}

/**
 * „Type on phone“ (0.8-pilot, Boby #229): jednokratni lokalni HTTP server u kućnoj mreži. [open] ga pokreće i vraća
 * sesiju sa URL-om za QR; null kad TV nema LAN IPv4 adresu ili server ne može da se veže.
 * [onQuery] dobija tekst upita (najviše 300 znakova) sa pozadinske niti; posle njega sesija se sama zatvara.
 * [onClosed] se zove tačno jednom, sa razlogom.
 */
interface PhoneInputPort {
    fun open(onQuery: (String) -> Unit, onClosed: (PhoneInputEnd) -> Unit): PhoneInputSession?

    /**
     * N4 (c), pregled 5.1: aplikacija ide u pozadinu (Activity.onStop) -> otvorena sesija se zatvara ([onClosed] sa
     * CLOSED), da upit sa telefona ne troši Claude dok se aplikacija ne vidi.
     */
    fun closeOpen() = Unit
}

interface PhoneInputSession {
    /** `http://<LAN IPv4>:<port>/t/<token>`; nikad se ne loguje. */
    val url: String

    /** Koliko još server prima upit (0 kad je istekao ili zatvoren). */
    fun remainingMs(): Long

    /** Zaustavlja server; posle ovoga token ne važi. Bezbedno je zvati više puta. */
    fun close()
}

enum class PhoneInputEnd { SUBMITTED, TIMEOUT, CLOSED, FAILED }
