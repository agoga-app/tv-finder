package rs.agoga.tvfinder.domain.usecase

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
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
        val model = settings.model.value
        val reservation = when (val r = guard.reserve(model)) {
            is SpendGuard.ReserveResult.Denied -> return AppResult.Err(r.error)
            is SpendGuard.ReserveResult.Granted -> r.reservation
        }
        var reply: ClaudeReply? = null
        try {
            reply = port.ask(QueryText.clip(query), model)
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
