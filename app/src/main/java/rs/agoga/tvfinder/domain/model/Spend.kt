package rs.agoga.tvfinder.domain.model

import java.time.YearMonth

/** Modeli koje Settings nudi (#055). */
object ClaudeModels {
    const val HAIKU = "claude-haiku-5-5"
    const val OPUS = "claude-opus-5-5"
    const val DEFAULT = HAIKU
    val choices = listOf(HAIKU, OPUS)
}

/** Cena po milion tokena u µUSD (1 USD = 1_000_000 µUSD), da bi računica bila u celim brojevima. */
data class ModelPrice(val inputMicrosPerMTok: Long, val outputMicrosPerMTok: Long)

/** Cene proverene 2026-12-17 (ODLUKE §2). Podešavanje, ne logika. */
object DefaultPrices {
    val table: Map<String, ModelPrice> = mapOf(
        ClaudeModels.HAIKU to ModelPrice(inputMicrosPerMTok = 100_000, outputMicrosPerMTok = 500_000),
        ClaudeModels.OPUS to ModelPrice(inputMicrosPerMTok = 4_000_000, outputMicrosPerMTok = 20_000_000),
    )
}

/** Mesečni limit (AD-4): Off ili 1–50 USD, podrazumevano 5 USD. */
sealed interface SpendLimit {
    data object Off : SpendLimit
    data class Usd(val usdMicros: Long) : SpendLimit

    companion object {
        val DEFAULT: SpendLimit = Usd(5_000_000)
        const val MIN_USD = 1
        const val MAX_USD = 50
    }
}

/** Potrošnja iz odgovora Anthropic-a; [model] je polje `model` iz odgovora. */
data class ClaudeUsage(val model: String, val inputTokens: Long, val outputTokens: Long)

/** Knjiga potrošnje za jedan mesec (AD-4). */
data class SpendLedger(val month: YearMonth, val usdMicros: Long)

/** Šta UI prikazuje u Settings („$1.20 of $5.00“). */
data class SpendStatus(
    val month: YearMonth,
    val spentMicros: Long,
    val reservedMicros: Long,
    val limit: SpendLimit,
    /** Prvi dan sledećeg meseca. */
    val resetsOn: java.time.LocalDate,
    val unknownModelSeen: String?,
) {
    val limitReached: Boolean
        get() = when (limit) {
            SpendLimit.Off -> true
            is SpendLimit.Usd -> spentMicros >= limit.usdMicros
        }
}
