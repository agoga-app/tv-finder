package rs.agoga.tvfinder.domain.usecase

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.ClaudeUsage
import rs.agoga.tvfinder.domain.model.ModelPrice
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.model.SpendStatus
import rs.agoga.tvfinder.domain.port.SettingsPort
import rs.agoga.tvfinder.domain.port.SpendLedgerPort
import java.time.Clock
import java.time.YearMonth

/**
 * Jedini koji piše potrošnju (AD-4, W1–W5). Svaki poziv ka Anthropic-u ide kroz [reserve] pa
 * [settle] / [settleFull] / [release]. Iznosi su u µUSD (Long), svaki poziv se zaokružuje naviše.
 */
class SpendGuard(
    private val settings: SettingsPort,
    private val ledger: SpendLedgerPort,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    /** Rezervacija pamti mesec u kome je napravljena (W2) i model iz zahteva (N2, #250: cena po njemu). */
    class Reservation internal constructor(val month: YearMonth, val micros: Long, val model: String) {
        internal var closed = false
    }

    sealed interface ReserveResult {
        data class Granted(val reservation: Reservation) : ReserveResult
        data class Denied(val error: AppError) : ReserveResult
    }

    private val mutex = Mutex()
    private val reserved = mutableMapOf<YearMonth, Long>()
    private var unknownModel: String? = null

    private val _status = MutableStateFlow(emptyStatus(YearMonth.now(clock), 0))
    val status: StateFlow<SpendStatus> = _status.asStateFlow()

    /** Učitava knjigu za tekući mesec (na start i kad se promeni limit). */
    suspend fun refresh() = mutex.withLock { publish(YearMonth.now(clock)) }

    /** Da li bi [reserve] za [model] sada prošao (za UI; ništa ne rezerviše). */
    suspend fun canAfford(model: String = settings.model.value): Boolean = mutex.withLock {
        denial(YearMonth.now(clock), reservationMicros(model)) == null
    }

    suspend fun reserve(model: String = settings.model.value): ReserveResult = mutex.withLock {
        val month = YearMonth.now(clock)
        val amount = reservationMicros(model)
        denial(month, amount)?.let { return@withLock ReserveResult.Denied(it) }
        reserved[month] = (reserved[month] ?: 0) + amount
        publish(month)
        ReserveResult.Granted(Reservation(month, amount, model))
    }

    /**
     * Odgovor sa `usage`: knjiži stvarni trošak (i kad pređe rezervaciju) u mesec rezervacije.
     * Cena je po modelu iz ZAHTEVA (rezervacije), ne po polju `model` iz odgovora (N2, Boby #250): API može da vrati
     * drugi oblik imena (npr. sa datumom), a to ne sme da poskupi Haiku poziv 40 puta.
     */
    suspend fun settle(reservation: Reservation, usage: ClaudeUsage) = close(reservation) {
        costMicros(usage, reservation.model)
    }

    /** Poziv bez `usage` koji je mogao da stigne do servera (istek, otkazivanje, prekid, 5xx bez tela): cela rezervacija (W1). */
    suspend fun settleFull(reservation: Reservation) = close(reservation) { reservation.micros }

    /** Zahtev dokazano nije poslat: bez troška. */
    suspend fun release(reservation: Reservation) = close(reservation) { 0L }

    private suspend fun close(reservation: Reservation, cost: () -> Long) = mutex.withLock {
        if (reservation.closed) return@withLock
        reservation.closed = true
        val month = reservation.month
        reserved[month] = ((reserved[month] ?: 0) - reservation.micros).coerceAtLeast(0)
        val c = cost()
        if (c > 0) ledger.write(month, ledger.read(month) + c)
        publish(YearMonth.now(clock))
    }

    private suspend fun denial(month: YearMonth, amount: Long): AppError? {
        val limit = settings.limit.value
        if (limit !is SpendLimit.Usd) return AppError.LimitOff
        val spent = ledger.read(month)
        return if (spent + (reserved[month] ?: 0) + amount > limit.usdMicros) AppError.SpendLimitReached else null
    }

    private suspend fun publish(month: YearMonth) {
        _status.value = emptyStatus(month, ledger.read(month))
    }

    private fun emptyStatus(month: YearMonth, spent: Long) = SpendStatus(
        month = month,
        spentMicros = spent,
        reservedMicros = reserved[month] ?: 0,
        limit = settings.limit.value,
        resetsOn = month.plusMonths(1).atDay(1),
        unknownModelSeen = unknownModel,
    )

    /** Najveća moguća cena poziva: 3.000 ulaznih + 2.048 izlaznih tokena (AD-4). */
    fun reservationMicros(model: String): Long = cost(priceFor(model), MAX_INPUT_TOKENS, MAX_OUTPUT_TOKENS)

    /**
     * Trošak poziva po ceni modela [requestedModel] (iz zahteva, N2); nepoznat traženi model -> najskuplja cena (W3).
     * Settings prijavljuje model iz odgovora kad nije u tabeli i nije oblik traženog (samo obaveštenje).
     */
    fun costMicros(usage: ClaudeUsage, requestedModel: String = usage.model): Long {
        val known = settings.prices[requestedModel]
        if (known == null) {
            unknownModel = requestedModel
        } else if (usage.model !in settings.prices && !usage.model.startsWith(requestedModel)) {
            unknownModel = usage.model
        }
        return cost(known ?: mostExpensive(), usage.inputTokens, usage.outputTokens)
    }

    private fun priceFor(model: String): ModelPrice = settings.prices[model] ?: mostExpensive()

    private fun mostExpensive(): ModelPrice =
        settings.prices.values.maxByOrNull { cost(it, MAX_INPUT_TOKENS, MAX_OUTPUT_TOKENS) }
            ?: error("tabela cena je prazna")

    companion object {
        const val MAX_INPUT_TOKENS = 3_000L
        const val MAX_OUTPUT_TOKENS = 2_048L

        /** ceil((in × cena_in + out × cena_out) / 1e6) µUSD (W4). */
        fun cost(price: ModelPrice, input: Long, output: Long): Long {
            val numerator = input * price.inputMicrosPerMTok + output * price.outputMicrosPerMTok
            return (numerator + 999_999) / 1_000_000
        }
    }
}
