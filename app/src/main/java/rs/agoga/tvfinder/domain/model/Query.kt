package rs.agoga.tvfinder.domain.model

enum class QuerySource { TYPED, SPOKEN }

/** Potvrđen upit (AD-3). Tekst se pre obrade skraćuje na [MAX_LENGTH]. */
data class Query(val id: Long, val text: String, val source: QuerySource = QuerySource.TYPED) {
    companion object {
        const val MAX_LENGTH = 300
    }
}

/** Preporuka od Claude-a razrešena u TMDB naslov (FR-4); [reason] je jedna rečenica na engleskom. */
data class Suggestion(val card: TitleCard, val reason: String)

sealed interface ClaudeStatus {
    /** Claude se ne zove (npr. živa pretraga). */
    data object NotAsked : ClaudeStatus
    data object Pending : ClaudeStatus
    data object Done : ClaudeStatus
    data class Unavailable(val cause: AppError) : ClaudeStatus
}

/** Stanje jednog upita (AD-3). ViewModel odbacuje stanje sa tuđim [queryId]. */
data class QueryState(
    val queryId: Long,
    val titles: List<TitleCard>,
    val suggestions: List<Suggestion>,
    val claude: ClaudeStatus,
    /** TMDB greška pretrage sirovog teksta, ako je bilo; titles je tada prazno ili od Claude-a. */
    val tmdbError: AppError? = null,
    val tmdbDone: Boolean = false,
    /**
     * Dostupnost u regionu TV-a za naslove i predloge (#202), stiže PRE nego što se naslov pokaže.
     * Naslov bez unosa = nepoznato (greška ili filter isključen): ne skriva se.
     */
    val availability: Map<TitleRef, Availability> = emptyMap(),
)

/** Odgovor Claude-a parsiran po šemi iz ODLUKE §3 (AD-2). */
data class ClaudeAnswer(
    val intent: ClaudeIntent,
    val searchQueries: List<ClaudeSearchQuery>,
    val recommendations: List<ClaudeRecommendation>,
)

enum class ClaudeIntent { TITLE, RECOMMEND, UNCLEAR }

/** [mediaType] null znači "any". */
data class ClaudeSearchQuery(val query: String, val mediaType: MediaType?, val year: Int?)

data class ClaudeRecommendation(
    val title: String,
    val originalTitle: String,
    val year: Int?,
    val mediaType: MediaType,
    val reason: String,
)
