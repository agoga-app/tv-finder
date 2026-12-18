package rs.agoga.tvfinder.domain.port

import rs.agoga.tvfinder.domain.model.AppResult

/** „Check“ za TMDB ključ (5.6, priča 2.1): jeftin poziv sa ključem, `GET /3/configuration`. 401/403 -> markRejected. */
interface TmdbKeyCheckPort {
    suspend fun checkKey(): AppResult<Unit>
}

/**
 * „Check“ za Claude ključ (5.6, priča 2.3): najmanji mogući zahtev. Adapter NE zove SpendGuard;
 * poziva se samo kroz [rs.agoga.tvfinder.domain.usecase.GuardedClaude.checkKey] (AD-4, NFR-4).
 */
interface ClaudePingPort {
    suspend fun ping(model: String): ClaudeReply
}
