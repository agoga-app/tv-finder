package rs.agoga.tvfinder.domain.port

import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.model.ClaudeUsage

/** Odgovor adaptera `data/claude` na jedan poziv (AD-2, AD-4). */
sealed interface ClaudeReply {
    data class Answered(val answer: ClaudeAnswer, val usage: ClaudeUsage) : ClaudeReply

    /**
     * Neuspeh. [usage] postoji ako je odgovor imao `usage` (refusal, max_tokens, loš JSON).
     * [maybeReachedServer] je false samo kad zahtev dokazano nije poslat (KeyMissing, DNS, odbijena veza);
     * tada SpendGuard radi release(), inače knjiži celu rezervaciju.
     */
    data class Failed(
        val error: AppError,
        val usage: ClaudeUsage?,
        val maybeReachedServer: Boolean,
    ) : ClaudeReply
}

/**
 * Claude Messages API (AD-2). Adapter ne zove SpendGuard: to radi [rs.agoga.tvfinder.domain.usecase.GuardedClaude].
 * Adapter ne hvata CancellationException.
 */
interface RecommendationPort {
    /** [query] je već skraćen na 300 znakova; [model] iz podešavanja. */
    suspend fun ask(query: String, model: String): ClaudeReply
}

/**
 * Priča 2.8 „Slično i dostupno“: Claude predlaže naslove slične traženom ([seed] pravi ClaudePrompt.similarSeed).
 * Kao i [RecommendationPort]: adapter ne zove SpendGuard (to radi GuardedClaude.similar) i ne hvata CancellationException.
 */
interface SimilarPort {
    suspend fun similar(seed: String, model: String): ClaudeReply
}
