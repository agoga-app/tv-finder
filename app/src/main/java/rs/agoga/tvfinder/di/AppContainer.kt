package rs.agoga.tvfinder.di

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.data.claude.ClaudeClient
import rs.agoga.tvfinder.data.keys.KeyStoreAdapter
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.selfcheck.SelfCheckClient
import rs.agoga.tvfinder.data.settings.SettingsAdapter
import rs.agoga.tvfinder.data.tmdb.TmdbClient
import rs.agoga.tvfinder.data.wikidata.WikidataClient
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.TmdbImages
import rs.agoga.tvfinder.domain.port.AppleIdPort
import rs.agoga.tvfinder.domain.port.ClaudePingPort
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.LauncherPort
import rs.agoga.tvfinder.domain.port.MaxIdPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import rs.agoga.tvfinder.domain.port.PhoneInputPort
import rs.agoga.tvfinder.domain.port.RegionPort
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.port.SelfCheckPort
import rs.agoga.tvfinder.domain.port.SettingsPort
import rs.agoga.tvfinder.domain.port.TmdbKeyCheckPort
import rs.agoga.tvfinder.domain.port.TmdbPort
import rs.agoga.tvfinder.domain.usecase.GuardedClaude
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.domain.usecase.QueryRouter
import rs.agoga.tvfinder.domain.usecase.SimilarFinder
import rs.agoga.tvfinder.domain.usecase.SpendGuard
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.platform.launcher.LauncherAdapter
import rs.agoga.tvfinder.platform.packages.InstalledAppsAdapter
import rs.agoga.tvfinder.platform.phoneinput.PhoneInputAdapter
import rs.agoga.tvfinder.platform.region.RegionAdapter

/**
 * Ručno spajanje (spine, di/): svi adapteri i slučajevi upotrebe žive koliko i proces. Bez DI biblioteke.
 * UI uzima zavisnosti odavde: `(application as TvFinderApp).container`.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Za kratke poslove koji nisu vezani za ekran (npr. učitavanje knjige potrošnje). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val keys: KeyStorePort = KeyStoreAdapter(appContext)

    private val settingsAdapter = SettingsAdapter(appContext)
    val settings: SettingsPort = settingsAdapter

    val spendGuard = SpendGuard(settingsAdapter, settingsAdapter)

    /** Jedan deljeni klijent (AD-10). */
    val http = Http.client()

    /** Region TV-a sa uređaja (#202): vremenska zona, pa Locale, pa RS. */
    val region: RegionPort = RegionAdapter()

    private val tmdbClient = TmdbClient(http, keys, TMDB_API, region)
    val tmdb: TmdbPort = tmdbClient
    private val claudeClient = ClaudeClient(http, keys, ANTHROPIC_API, region)
    val claudePort: RecommendationPort = claudeClient

    /** 5.6: „Check“ na ekranu Keys; Claude provera ide samo kroz [claude] (SpendGuard). */
    val tmdbKeyCheck: TmdbKeyCheckPort = tmdbClient
    private val claudePing: ClaudePingPort = claudeClient
    private val wikidata = WikidataClient(http, WIKIDATA_API)
    val netflixIds: NetflixIdPort = wikidata
    val maxIds: MaxIdPort = wikidata
    val appleIds: AppleIdPort = wikidata

    val claude = GuardedClaude(claudePort, spendGuard, settings)

    /** Recenzent N3: jedini izlaz Claude provere ključa, uvek kroz SpendGuard; ping port ostaje privatan. */
    val checkClaudeKey: suspend () -> AppResult<Unit> = { claude.checkKey(claudePing) }
    val checkTmdbKey: suspend () -> AppResult<Unit> = { tmdbKeyCheck.checkKey() }
    val queryRouter = QueryRouter(tmdb, claude)

    /** Priča 2.8: „Similar, streaming in <zemlja>“; Claude samo kroz [claude] (SpendGuard), dostupnost iz istog keša. */
    private val similarFinder = SimilarFinder(tmdb, claude, claudeClient)
    val findSimilar: suspend (List<TitleCard>) -> SimilarFinder.Outcome = { similarFinder.find(it) }
    val launchPlanner = LaunchPlanner(netflixIds, maxIds = maxIds, appleIds = appleIds)

    val installedApps: InstalledAppsPort = InstalledAppsAdapter(appContext)
    val launcher: LauncherPort = LauncherAdapter(appContext, installedApps)

    /** Samoprovera (priča 5.5): ISTI [http] i isti Wikidata zahtev kao ostatak aplikacije; Claude se ne zove. */
    val selfCheck: SelfCheckPort = SelfCheckClient(http, keys, TMDB_API, WIKIDATA_API, installedApps)

    /** „Type on phone“ (0.8-pilot): lokalni server samo u kućnoj mreži, ne zove nijednu spoljnu adresu. */
    val phoneInput: PhoneInputPort = PhoneInputAdapter()

    init {
        appScope.launch { spendGuard.refresh() }
    }

    /** Jedine adrese sa kojima aplikacija razgovara (AD-14); test proverava da ih nema više. */
    companion object Hosts {
        const val TMDB_API = "https://api.themoviedb.org/3/"
        const val TMDB_IMAGES = TmdbImages.BASE
        const val ANTHROPIC_API = "https://api.anthropic.com/v1/messages"
        const val WIKIDATA_API = "https://www.wikidata.org/w/api.php"
        val ALL = listOf(TMDB_API, TMDB_IMAGES, ANTHROPIC_API, WIKIDATA_API)
    }
}
