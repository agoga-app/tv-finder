package rs.agoga.tvfinder.ui.settings

import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.domain.model.CheckOutcome
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.SelfCheckReport
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.ServiceInfo
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.model.SpendStatus
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.RegionPort
import rs.agoga.tvfinder.domain.port.SelfCheckPort
import rs.agoga.tvfinder.domain.port.SettingsPort
import rs.agoga.tvfinder.ui.ScreenViewModel
import rs.agoga.tvfinder.util.diag.DiagLog

/** Jedna usluga iz kataloga u kartici „Apps on this TV“ (priča 5.6). */
data class AppRow(val name: String, val installed: Boolean)

/** Stanje samoprovere na ekranu (priča 5.5). */
sealed interface SelfCheckUi {
    data object Idle : SelfCheckUi
    data object Running : SelfCheckUi
    data class Done(val report: SelfCheckReport) : SelfCheckUi
}

data class SettingsUiState(
    val model: String = ClaudeModels.DEFAULT,
    /** null = Off. */
    val limitUsd: Int? = SettingsViewModel.DEFAULT_LIMIT,
    val spentMicros: Long = 0,
    val resetsOn: LocalDate? = null,
    /** Sve usluge iz kataloga, redom iz kataloga; prazno kad ekran nema InstalledAppsPort. */
    val apps: List<AppRow> = emptyList(),
    /** Region posle poslednjeg „Check again“; null = ekran koristi region koji je dobio spolja. */
    val region: DetectedRegion? = null,
    val selfCheckAvailable: Boolean = false,
    val selfCheck: SelfCheckUi = SelfCheckUi.Idle,
    /** Red „Diagnostic log“ postoji samo u debug buildu (priča 5.7). */
    val diagAvailable: Boolean = false,
    val diagOn: Boolean = false,
) {
    val limitReached: Boolean get() = limitUsd != null && spentMicros >= limitUsd * 1_000_000L
}

/**
 * E4 Settings: model, mesečni limit (Off, $1 – $50, korak $1), potrošnja ovog meseca. Čuva se odmah.
 * Priča 5.6: „Apps on this TV“ (iz kataloga, bez nabrajanja usluga u kodu) i „Check again“.
 * Priča 5.5: „Run self-check“. Priča 5.7: zastavica dijagnostike (samo debug build).
 */
class SettingsViewModel(
    private val settings: SettingsPort,
    spendStatus: StateFlow<SpendStatus>,
    /** SpendGuard.refresh: knjiga se ponovo čita kad se promeni limit. */
    private val refreshSpend: suspend () -> Unit = {},
    testScope: CoroutineScope? = null,
    private val installedApps: InstalledAppsPort? = null,
    private val regionPort: RegionPort? = null,
    private val selfCheck: SelfCheckPort? = null,
    private val catalog: () -> List<ServiceInfo> = { ServiceCatalog.all },
    private val diagAvailable: Boolean = DiagLog.available,
    private val diagEnabled: () -> Boolean = { DiagLog.enabled },
    private val setDiag: (Boolean) -> Unit = DiagLog::setEnabled,
) : ScreenViewModel(testScope) {

    private data class Local(
        val region: DetectedRegion? = null,
        val selfCheck: SelfCheckUi = SelfCheckUi.Idle,
        val diagOn: Boolean = false,
    )

    private val local = MutableStateFlow(Local(diagOn = diagAvailable && diagEnabled()))

    private val _state = MutableStateFlow(
        SettingsUiState(selfCheckAvailable = selfCheck != null, diagAvailable = diagAvailable),
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        val installed: Flow<Set<ServiceId>?> = installedApps?.installed ?: flowOf(null)
        scope.launch {
            combine(settings.model, settings.limit, spendStatus, installed, local) { model, limit, spend, apps, loc ->
                SettingsUiState(
                    model = model,
                    limitUsd = toUsd(limit),
                    spentMicros = spend.spentMicros,
                    resetsOn = spend.resetsOn,
                    apps = apps?.let { set -> catalog().map { AppRow(it.displayName, it.id in set) } }.orEmpty(),
                    region = loc.region,
                    selfCheckAvailable = selfCheck != null,
                    selfCheck = loc.selfCheck,
                    diagAvailable = diagAvailable,
                    diagOn = loc.diagOn,
                )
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

    /** „Check again“ (priča 5.6, #194): ponovo čita instalirane usluge i region TV-a. */
    fun checkAgain() {
        installedApps?.refresh()
        val region = regionPort?.refresh()
        local.update { it.copy(region = region ?: it.region) }
    }

    /** „Run self-check“ (priča 5.5). Pritisak dok provera traje ne pokreće novu. */
    fun runSelfCheck() {
        val check = selfCheck ?: return
        if (local.value.selfCheck == SelfCheckUi.Running) return
        local.update { it.copy(selfCheck = SelfCheckUi.Running) }
        scope.launch {
            // M2 (pregled 0.12): neočekivan izuzetak ne sme da ostavi „Checking…“ ni da obori aplikaciju.
            val report = try {
                check.run()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SelfCheckReport(CheckOutcome.Unexpected, CheckOutcome.Unexpected, emptyList())
            }
            local.update { it.copy(selfCheck = SelfCheckUi.Done(report)) }
        }
    }

    /** Dijagnostička zastavica (priča 5.7): samo u debug buildu, samo za ovaj proces. */
    fun toggleDiag() {
        if (!diagAvailable) return
        setDiag(!local.value.diagOn)
        local.update { it.copy(diagOn = diagEnabled()) }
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
