package rs.agoga.tvfinder.ui.pending

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/*
 * PRIVREMENO (prototip, Boby #188). Oblici portova i modela iz ARCHITECTURE-SPINE.md, dok Amelia-data
 * ne komituje domain/ ("proto: domain portovi"). Posle `git merge proto-data` ovaj fajl se briše,
 * a ViewModel-i prelaze na rs.agoga.tvfinder.domain. UI ne pravi ništa pod domain/.
 */

enum class MediaType { MOVIE, TV }

data class TitleRef(val mediaType: MediaType, val tmdbId: Int)

data class TitleCard(val ref: TitleRef, val title: String, val year: Int?, val posterPath: String?)

data class Suggestion(val card: TitleCard, val reason: String)

enum class QuerySource { TYPED, SPOKEN }

data class Query(val id: Long, val text: String, val source: QuerySource = QuerySource.TYPED)

enum class ApiKey { TMDB, ANTHROPIC }

sealed interface AppError {
    data object NoNetwork : AppError
    data class KeyMissing(val which: ApiKey) : AppError
    data class KeyRejected(val which: ApiKey) : AppError
    data class RateLimited(val which: ApiKey) : AppError
    data class ServiceDown(val which: ApiKey) : AppError
    data class BadResponse(val which: ApiKey) : AppError
    data class Timeout(val which: ApiKey) : AppError
    data object SpendLimitReached : AppError
    data object LimitOff : AppError
}

sealed interface ClaudeStatus {
    data object Pending : ClaudeStatus
    data object Done : ClaudeStatus
    data class Unavailable(val cause: AppError) : ClaudeStatus
}

/** AD-3. [titlesError] je moja pretpostavka: spine ne kaže kako QueryState nosi grešku TMDB-a. */
data class QueryState(
    val queryId: Long,
    val titles: List<TitleCard>,
    val suggestions: List<Suggestion>,
    val claude: ClaudeStatus,
    val titlesLoading: Boolean = false,
    val titlesError: AppError? = null,
)

interface QueryRouter {
    fun run(query: Query): Flow<QueryState>
}

enum class ServiceId { NETFLIX, MAX, DISNEY_PLUS }

/** Jedna usluga iz TMDB watch/providers za RS; [service] je null kad usluga nije u ServiceCatalog-u. */
data class ProviderOffer(val name: String, val service: ServiceId?)

data class Availability(
    val flatrate: List<ProviderOffer>,
    val rent: List<ProviderOffer>,
    val buy: List<ProviderOffer>,
)

data class TitleDetails(
    val card: TitleCard,
    val originalTitle: String?,
    val overview: String,
    val availability: Availability,
)

sealed interface DetailsResult {
    data class Ok(val details: TitleDetails) : DetailsResult
    data class Failed(val error: AppError) : DetailsResult
}

interface TitleDetailsPort {
    suspend fun details(ref: TitleRef): DetailsResult
}

interface InstalledAppsPort {
    val installed: StateFlow<Set<ServiceId>>
    fun refresh()
}

sealed interface LaunchPlan {
    val serviceId: ServiceId

    data class TitleLink(override val serviceId: ServiceId, val uri: String) : LaunchPlan
    data class Home(override val serviceId: ServiceId, val searchHint: String) : LaunchPlan
}

interface LaunchPlanner {
    suspend fun plan(details: TitleDetails, service: ServiceId): LaunchPlan
}

enum class LaunchOutcome { OpenedTitle, OpenedHome, NeedsHome, ServiceUnavailable }

interface LauncherPort {
    fun launch(plan: LaunchPlan): LaunchOutcome
}

enum class KeyState { Missing, Saved, Rejected }

data class KeyStatus(val state: KeyState, val lastFour: String?)

interface KeyStorePort {
    val status: StateFlow<Map<ApiKey, KeyStatus>>
    suspend fun save(which: ApiKey, value: String)
}

enum class ClaudeModel(val id: String) { HAIKU("claude-haiku-5-5"), OPUS("claude-opus-5-5") }

/** Limit u celim dolarima; null = Off. */
data class AppSettings(val model: ClaudeModel = ClaudeModel.HAIKU, val limitUsd: Int? = 5)

interface SettingsPort {
    val settings: StateFlow<AppSettings>
    suspend fun setModel(model: ClaudeModel)
    suspend fun setLimit(limitUsd: Int?)
}

interface SpendGuard {
    /** Potrošnja ovog meseca u µUSD (AD-4). */
    val spentThisMonthMicros: StateFlow<Long>
}
