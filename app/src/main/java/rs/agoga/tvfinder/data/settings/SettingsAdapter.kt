package rs.agoga.tvfinder.data.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.DefaultPrices
import rs.agoga.tvfinder.domain.model.ModelPrice
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.port.SettingsPort
import rs.agoga.tvfinder.domain.port.SpendLedgerPort
import java.time.YearMonth

/** Podešavanja i knjiga potrošnje u privatnim SharedPreferences (AD-4). Knjigu piše samo SpendGuard. */
class SettingsAdapter(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : SettingsPort, SpendLedgerPort {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _model = MutableStateFlow(prefs.getString(K_MODEL, null) ?: ClaudeModels.DEFAULT)
    override val model: StateFlow<String> = _model.asStateFlow()

    private val _limit = MutableStateFlow(readLimit())
    override val limit: StateFlow<SpendLimit> = _limit.asStateFlow()

    override val prices: Map<String, ModelPrice> = DefaultPrices.table

    override fun setModel(model: String) {
        prefs.edit().putString(K_MODEL, model).apply()
        _model.value = model
    }

    override fun setLimit(limit: SpendLimit) {
        val clamped = when (limit) {
            SpendLimit.Off -> limit
            is SpendLimit.Usd -> SpendLimit.Usd(
                limit.usdMicros.coerceIn(SpendLimit.MIN_USD * 1_000_000L, SpendLimit.MAX_USD * 1_000_000L),
            )
        }
        prefs.edit().putLong(K_LIMIT, (clamped as? SpendLimit.Usd)?.usdMicros ?: OFF).apply()
        _limit.value = clamped
    }

    override suspend fun read(month: YearMonth): Long = withContext(io) { prefs.getLong(ledgerKey(month), 0L) }

    override suspend fun write(month: YearMonth, usdMicros: Long) = withContext(io) {
        prefs.edit().putLong(ledgerKey(month), usdMicros).commit()
        Unit
    }

    private fun readLimit(): SpendLimit {
        if (!prefs.contains(K_LIMIT)) return SpendLimit.DEFAULT
        val v = prefs.getLong(K_LIMIT, OFF)
        return if (v == OFF) SpendLimit.Off else SpendLimit.Usd(v)
    }

    private fun ledgerKey(month: YearMonth) = "spend_$month"

    private companion object {
        const val PREFS = "tvfinder_settings"
        const val K_MODEL = "claude_model"
        const val K_LIMIT = "limit_usd_micros"
        const val OFF = -1L
    }
}
