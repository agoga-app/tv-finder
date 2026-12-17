package rs.agoga.tvfinder.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.DefaultPrices
import rs.agoga.tvfinder.domain.model.ModelPrice
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.port.SettingsPort
import rs.agoga.tvfinder.domain.port.SpendLedgerPort
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

class FakeSettings(
    model: String = ClaudeModels.HAIKU,
    limit: SpendLimit = SpendLimit.DEFAULT,
) : SettingsPort {
    override val model = MutableStateFlow(model)
    override fun setModel(model: String) { this.model.value = model }
    override val limit = MutableStateFlow(limit)
    override fun setLimit(limit: SpendLimit) { this.limit.value = limit }
    override val prices: Map<String, ModelPrice> = DefaultPrices.table
}

class FakeLedger : SpendLedgerPort {
    val months = mutableMapOf<YearMonth, Long>()
    override suspend fun read(month: YearMonth): Long = months[month] ?: 0
    override suspend fun write(month: YearMonth, usdMicros: Long) { months[month] = usdMicros }
}

/** Sat koji test pomera. */
class MutableClock(var instant: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = instant
}
