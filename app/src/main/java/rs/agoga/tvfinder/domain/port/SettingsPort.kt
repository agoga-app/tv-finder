package rs.agoga.tvfinder.domain.port

import kotlinx.coroutines.flow.StateFlow
import rs.agoga.tvfinder.domain.model.ModelPrice
import rs.agoga.tvfinder.domain.model.SpendLimit
import java.time.YearMonth

/** Podešavanja (AD-4): model, limit, cene po MTok. Adapteri ne pišu u podešavanja. */
interface SettingsPort {
    /** Podrazumevano `claude-haiku-5-5`. */
    val model: StateFlow<String>
    fun setModel(model: String)

    /** Podrazumevano 5 USD; Off ili 1–50 USD. */
    val limit: StateFlow<SpendLimit>
    fun setLimit(limit: SpendLimit)

    /** Cene po modelu (DefaultPrices.table). */
    val prices: Map<String, ModelPrice>
}

/** Knjiga potrošnje po mesecu. Piše je samo SpendGuard (AD-4). */
interface SpendLedgerPort {
    suspend fun read(month: YearMonth): Long
    suspend fun write(month: YearMonth, usdMicros: Long)
}
