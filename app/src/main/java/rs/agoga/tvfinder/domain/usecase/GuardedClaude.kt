package rs.agoga.tvfinder.domain.usecase

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.port.ClaudePingPort
import rs.agoga.tvfinder.domain.port.ClaudeReply
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.port.SettingsPort

/** Claude poziv kroz SpendGuard (AD-4): reserve pre, knjiženje u finally pod NonCancellable. */
class GuardedClaude(
    private val port: RecommendationPort,
    private val guard: SpendGuard,
    private val settings: SettingsPort,
) {
    suspend fun ask(query: String): AppResult<ClaudeAnswer> {
        val q = QueryText.clip(query)
        return guarded { model -> port.ask(q, model) }
    }

    /**
     * „Check“ za Claude ključ (5.6, priča 2.3): isti put kroz SpendGuard kao pravi upit. Kad je limit Off ili
     * dostignut, reserve odbija i ništa se ne šalje (LimitOff / SpendLimitReached, NFR-4).
     */
    suspend fun checkKey(ping: ClaudePingPort): AppResult<Unit> = when (val r = guarded { model -> ping.ping(model) }) {
        is AppResult.Ok -> AppResult.Ok(Unit)
        is AppResult.Err -> r
    }

    private suspend fun guarded(call: suspend (model: String) -> ClaudeReply): AppResult<ClaudeAnswer> {
        val model = settings.model.value
        val reservation = when (val r = guard.reserve(model)) {
            is SpendGuard.ReserveResult.Denied -> return AppResult.Err(r.error)
            is SpendGuard.ReserveResult.Granted -> r.reservation
        }
        var reply: ClaudeReply? = null
        try {
            reply = call(model)
        } finally {
            withContext(NonCancellable) {
                when (val done = reply) {
                    null -> guard.settleFull(reservation)
                    is ClaudeReply.Answered -> guard.settle(reservation, done.usage)
                    is ClaudeReply.Failed -> when {
                        done.usage != null -> guard.settle(reservation, done.usage)
                        done.maybeReachedServer -> guard.settleFull(reservation)
                        else -> guard.release(reservation)
                    }
                }
            }
        }
        return when (val done = reply!!) {
            is ClaudeReply.Answered -> AppResult.Ok(done.answer)
            is ClaudeReply.Failed -> AppResult.Err(done.error)
        }
    }
}
