package rs.agoga.tvfinder.ui.settings

import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.model.SpendStatus
import rs.agoga.tvfinder.domain.port.SettingsPort
import rs.agoga.tvfinder.ui.ScreenViewModel

data class SettingsUiState(
    val model: String = ClaudeModels.DEFAULT,
    /** null = Off. */
    val limitUsd: Int? = SettingsViewModel.DEFAULT_LIMIT,
    val spentMicros: Long = 0,
    val resetsOn: LocalDate? = null,
) {
    val limitReached: Boolean get() = limitUsd != null && spentMicros >= limitUsd * 1_000_000L
}

/** E4 Settings: model, mesečni limit (Off, $1 – $50, korak $1), potrošnja ovog meseca. Čuva se odmah. */
class SettingsViewModel(
    private val settings: SettingsPort,
    spendStatus: StateFlow<SpendStatus>,
    /** SpendGuard.refresh: knjiga se ponovo čita kad se promeni limit. */
    private val refreshSpend: suspend () -> Unit = {},
    testScope: CoroutineScope? = null,
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        scope.launch {
            combine(settings.model, settings.limit, spendStatus) { model, limit, spend ->
                SettingsUiState(model, toUsd(limit), spend.spentMicros, spend.resetsOn)
            }.collect { _state.value = it }
        }
    }

    fun selectModel(model: String) {
        settings.setModel(model)
    }

    /** Levo/desno na redu limita. */
    fun stepLimit(up: Boolean) {
        val next = nextLimit(_state.value.limitUsd, up)
        settings.setLimit(next?.let { SpendLimit.Usd(it * 1_000_000L) } ?: SpendLimit.Off)
        scope.launch { refreshSpend() }
    }

    companion object {
        const val DEFAULT_LIMIT = 5

        fun toUsd(limit: SpendLimit): Int? = (limit as? SpendLimit.Usd)?.let { (it.usdMicros / 1_000_000L).toInt() }

        fun nextLimit(current: Int?, up: Boolean): Int? = when {
            current == null -> if (up) SpendLimit.MIN_USD else null
            up -> minOf(current + 1, SpendLimit.MAX_USD)
            current <= SpendLimit.MIN_USD -> null
            else -> current - 1
        }

        /** „$1.20“; µUSD se zaokružuju naviše na cent, da prikaz ne bude manji od knjige. */
        fun usd(micros: Long): String = String.format(Locale.US, "$%.2f", ((micros + 9_999) / 10_000) / 100.0)
    }
}
