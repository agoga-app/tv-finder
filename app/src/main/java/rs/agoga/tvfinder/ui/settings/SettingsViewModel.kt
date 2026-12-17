package rs.agoga.tvfinder.ui.settings

import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.ui.ScreenViewModel
import rs.agoga.tvfinder.ui.pending.ClaudeModel
import rs.agoga.tvfinder.ui.pending.SettingsPort
import rs.agoga.tvfinder.ui.pending.SpendGuard

data class SettingsUiState(
    val model: ClaudeModel = ClaudeModel.HAIKU,
    /** null = Off. */
    val limitUsd: Int? = SettingsViewModel.DEFAULT_LIMIT,
    val spentMicros: Long = 0,
) {
    val limitReached: Boolean get() = limitUsd != null && spentMicros >= limitUsd * 1_000_000L
}

/** E4 Settings: model, mesečni limit (Off, $1 – $50, korak $1), potrošnja ovog meseca. Čuva se odmah. */
class SettingsViewModel(
    private val settings: SettingsPort,
    spendGuard: SpendGuard,
    private val today: () -> LocalDate = LocalDate::now,
    testScope: CoroutineScope? = null,
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        scope.launch {
            combine(settings.settings, spendGuard.spentThisMonthMicros) { s, spent ->
                SettingsUiState(s.model, s.limitUsd, spent)
            }.collect { _state.value = it }
        }
    }

    fun selectModel(model: ClaudeModel) {
        scope.launch { settings.setModel(model) }
    }

    /** Levo/desno na redu limita. */
    fun stepLimit(up: Boolean) {
        val next = nextLimit(_state.value.limitUsd, up)
        _state.value = _state.value.copy(limitUsd = next)
        scope.launch { settings.setLimit(next) }
    }

    /** Prvi dan sledećeg meseca, kad knjiga počinje od nule (AD-4). */
    fun resetDate(): LocalDate = today().withDayOfMonth(1).plusMonths(1)

    companion object {
        const val DEFAULT_LIMIT = 5
        const val MAX_LIMIT = 50

        fun nextLimit(current: Int?, up: Boolean): Int? = when {
            current == null -> if (up) 1 else null
            up -> minOf(current + 1, MAX_LIMIT)
            current <= 1 -> null
            else -> current - 1
        }

        /** „$1.20“; µUSD se zaokružuju naviše na cent, da prikaz ne bude manji od knjige. */
        fun usd(micros: Long): String = String.format(Locale.US, "$%.2f", ((micros + 9_999) / 10_000) / 100.0)
    }
}
