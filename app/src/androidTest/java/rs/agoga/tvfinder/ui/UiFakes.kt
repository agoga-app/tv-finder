package rs.agoga.tvfinder.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.DefaultPrices
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.LaunchOutcome
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.ModelPrice
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.RegionSource
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.ClaudeReply
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.LauncherPort
import rs.agoga.tvfinder.domain.port.MaxIdPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import rs.agoga.tvfinder.domain.port.PhoneInputEnd
import rs.agoga.tvfinder.domain.port.PhoneInputPort
import rs.agoga.tvfinder.domain.port.PhoneInputSession
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.port.RegionPort
import rs.agoga.tvfinder.domain.port.SelfCheckPort
import rs.agoga.tvfinder.domain.port.SettingsPort
import rs.agoga.tvfinder.domain.port.SpendLedgerPort
import rs.agoga.tvfinder.domain.port.TmdbPort
import rs.agoga.tvfinder.domain.usecase.GuardedClaude
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.domain.usecase.QueryRouter
import rs.agoga.tvfinder.domain.usecase.SimilarFinder
import rs.agoga.tvfinder.domain.usecase.SpendGuard
import java.time.YearMonth

/*
 * Lažnjaci za Compose UI testove (#255): nijedan ne otvara mrežu, nema pravih ključeva (stanje ključa je samo
 * "Saved(last4)", vrednost se nikad ne čita), adresa „Type on phone“ je izmišljena i ne sluša se.
 */

val NETFLIX = Provider(8, "Netflix", null)
val MAX = Provider(1899, "Max", null)

fun card(id: Int, title: String, year: Int = 2017) =
    // Bez plakata (nema mreže za slike), pa dovoljno glasova da kartica nije „šum“ (ResultRanking.isNoise).
    TitleCard(TitleRef(MediaType.TV, id), title, title, year, "Overview of $title.", posterPath = null, popularity = 50.0, voteCount = 5_000, backdropPath = null)

val DARK = card(1, "Dark")
val DARK_MATTER = card(2, "Dark Matter", 2015)
val DARK_WINDS = card(3, "Dark Winds", 2022)

class FakeKeys(initial: KeyState = KeyState.Saved("WXYZ")) : KeyStorePort {
    private val states = KeyKind.entries.associateWith { MutableStateFlow(initial) }
    val saved = mutableMapOf<KeyKind, String>()
    override fun state(kind: KeyKind): StateFlow<KeyState> = states.getValue(kind)
    override suspend fun read(kind: KeyKind): String? = null
    override suspend fun save(kind: KeyKind, value: String) {
        saved[kind] = value
        states.getValue(kind).value = KeyState.Saved(value.takeLast(4))
    }
    override suspend fun remove(kind: KeyKind) { states.getValue(kind).value = KeyState.Missing }
    override suspend fun markRejected(kind: KeyKind) = Unit
}

class FakeTmdb(
    private val results: List<TitleCard> = listOf(DARK, DARK_MATTER, DARK_WINDS),
    private val availability: Availability = Availability(listOf(NETFLIX, MAX), emptyList(), emptyList()),
) : TmdbPort {
    override suspend fun searchMulti(query: String) = AppResult.Ok(results.filter { it.title.contains(query.trim(), ignoreCase = true) })
    override suspend fun search(query: String, mediaType: MediaType?, year: Int?) = searchMulti(query)
    override suspend fun details(ref: TitleRef) =
        AppResult.Ok(TitleDetails(results.first { it.ref == ref }, null, 3, availability, wikidataId = "Q1"))
    override suspend fun watchProviders(ref: TitleRef) = AppResult.Ok(availability)
}

/** Claude nikad ne odgovara: rezultati su samo naslovi iz TMDB-a, uz poruku (FR-2). */
object NoClaude : RecommendationPort {
    override suspend fun ask(query: String, model: String) =
        ClaudeReply.Failed(AppError.ServiceDown(Backend.ANTHROPIC), usage = null, maybeReachedServer = false)
}

/**
 * Claude odgovara „unclear“ (bez predloga): upit nema poruku CLAUDE_DOWN. Za test „Similar“ (priča 2.8), jer posle
 * CLAUDE_DOWN „Similar“ namerno ne zove Claude (N1, pregled 2.8).
 */
object UnclearClaude : RecommendationPort {
    override suspend fun ask(query: String, model: String) = ClaudeReply.Answered(
        rs.agoga.tvfinder.domain.model.ClaudeAnswer(rs.agoga.tvfinder.domain.model.ClaudeIntent.UNCLEAR, emptyList(), emptyList()),
        rs.agoga.tvfinder.domain.model.ClaudeUsage(ClaudeModels.HAIKU, 10, 10),
    )
}

class FakeSettings : SettingsPort, SpendLedgerPort {
    override val model = MutableStateFlow(ClaudeModels.HAIKU)
    override fun setModel(model: String) { this.model.value = model }
    override val limit = MutableStateFlow(SpendLimit.DEFAULT)
    override fun setLimit(limit: SpendLimit) { this.limit.value = limit }
    override val prices: Map<String, ModelPrice> = DefaultPrices.table
    private val months = mutableMapOf<YearMonth, Long>()
    override suspend fun read(month: YearMonth): Long = months[month] ?: 0
    override suspend fun write(month: YearMonth, usdMicros: Long) { months[month] = usdMicros }
}

class FakeInstalled(initial: Set<ServiceId> = setOf(ServiceId.NETFLIX, ServiceId.MAX)) : InstalledAppsPort {
    override val installed = MutableStateFlow(initial)
    var refreshes = 0
    override fun refresh() { refreshes++ }
}

class FakeLauncher : LauncherPort {
    val launched = mutableListOf<LaunchPlan>()
    override fun launch(plan: LaunchPlan): LaunchOutcome {
        launched += plan
        return LaunchOutcome.OpenedTitle
    }
}

/** Server „Type on phone“ koji ne postoji: sesija sa izmišljenom adresom, test sam šalje upit ili zatvara. */
class FakePhone : PhoneInputPort {
    var opened = 0
    var closed = 0
    private var onQuery: ((String) -> Unit)? = null
    private var onClosed: ((PhoneInputEnd) -> Unit)? = null

    override fun open(onQuery: (String) -> Unit, onClosed: (PhoneInputEnd) -> Unit): PhoneInputSession {
        opened++
        this.onQuery = onQuery
        this.onClosed = onClosed
        return object : PhoneInputSession {
            override val url = "http://10.0.2.99:8999/t/0000000000000000"
            override fun remainingMs() = 120_000L
            override fun close() { closed++ }
        }
    }

    /** Kao da je telefon poslao upit. */
    fun submit(text: String) = onQuery?.invoke(text)
}

class FakeRegion : RegionPort {
    override val region = DetectedRegion("RS", RegionSource.DEFAULT)
}

/** Sve zavisnosti ekrana iz lažnjaka (umesto AppContainer-a). */
class TestDeps(
    val keys: FakeKeys = FakeKeys(),
    val tmdb: FakeTmdb = FakeTmdb(),
    val phone: FakePhone = FakePhone(),
    val launcher: FakeLauncher = FakeLauncher(),
    netflixId: String? = "80100172",
    maxId: String? = null,
    /** 5.6: „Check“ na ekranu Keys (lažni ishod, bez mreže). */
    checkTmdbKey: (suspend () -> AppResult<Unit>)? = null,
    /** Samoprovera za Settings (priča 5.5); null = red se ne prikazuje. */
    val selfCheck: SelfCheckPort? = null,
    val installed: FakeInstalled = FakeInstalled(),
    /** Priča 2.8: lažni SimilarFinder.find (bez Claude-a i mreže); null = bez reda „Similar“. */
    findSimilar: (suspend (List<TitleCard>) -> SimilarFinder.Outcome)? = null,
    /** Claude za upit; podrazumevano ne radi (FR-2). */
    claude: RecommendationPort = NoClaude,
) {
    private val settings = FakeSettings()
    private val spendGuard = SpendGuard(settings, settings)
    private val planner = LaunchPlanner(
        object : NetflixIdPort { override suspend fun netflixId(wikidataId: String) = netflixId },
        maxIds = object : MaxIdPort { override suspend fun maxId(wikidataId: String) = maxId },
    )
    val ui = UiDeps(
        queryRouter = QueryRouter(tmdb, GuardedClaude(claude, spendGuard, settings)),
        tmdb = tmdb,
        installedApps = installed,
        launchPlanner = planner,
        launcher = launcher,
        keyStore = keys,
        settings = settings,
        spendGuard = spendGuard,
        region = FakeRegion(),
        phoneInput = phone,
        checkTmdbKey = checkTmdbKey,
        selfCheck = selfCheck,
        findSimilar = findSimilar,
    )
}
