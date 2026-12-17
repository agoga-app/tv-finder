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
 * PROTOTIP (#200, item 6): Max ID iz Wikidata P8298 („HBO Max ID“), npr. "movie/<uuid>" ili "show/<uuid>";
 * vrednost je putanja posle https://play.max.com/ (formatter P1630). Null ako nema ili greška.
 */
interface MaxIdPort {
    suspend fun maxId(wikidataId: String): String?
}
