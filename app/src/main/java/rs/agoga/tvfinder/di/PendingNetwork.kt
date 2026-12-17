package rs.agoga.tvfinder.di

import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Backend
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.ClaudeReply
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.port.TmdbPort

/**
 * PRIVREMENO (prototip): mrežni adapteri čekaju Bobyjevo DA za OkHttp i kotlinx.serialization u
 * katalogu (#190). Do tada svaki poziv vraća ServiceDown, a Claude poziv se ne šalje (release, bez troška).
 */
internal object PendingNetwork {
    object Tmdb : TmdbPort {
        private val down = AppResult.Err(AppError.ServiceDown(Backend.TMDB))
        override suspend fun searchMulti(query: String): AppResult<List<TitleCard>> = down
        override suspend fun search(query: String, mediaType: MediaType?, year: Int?): AppResult<List<TitleCard>> = down
        override suspend fun details(ref: TitleRef): AppResult<TitleDetails> = down
    }

    object Claude : RecommendationPort {
        override suspend fun ask(query: String, model: String): ClaudeReply =
            ClaudeReply.Failed(AppError.ServiceDown(Backend.ANTHROPIC), usage = null, maybeReachedServer = false)
    }

    object NetflixIds : NetflixIdPort {
        override suspend fun netflixId(wikidataId: String): String? = null
    }
}
