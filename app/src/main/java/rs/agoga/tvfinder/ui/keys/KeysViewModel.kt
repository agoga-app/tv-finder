package rs.agoga.tvfinder.ui.keys

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.KeyCheckResult
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyShape
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.ui.ScreenViewModel

/**
 * Stanje ekrana Keys. Uneti tekst postoji samo dok se ne sačuva; posle čuvanja se briše iz stanja.
 * toString ne ispisuje unos (AD-1: ključ nikad u logu).
 */
class KeysUiState(
    val tmdbInput: String = "",
    val anthropicInput: String = "",
    val status: Map<KeyKind, KeyState> = KeyKind.entries.associateWith { KeyState.Missing },
    val saving: Boolean = false,
    /** Ključevi čiji nalepljen tekst nema oblik ključa (#200): „Key looks incomplete. Paste it again.“ */
    val incomplete: Set<KeyKind> = emptySet(),
    /** „Check“ (5.6): u toku ili poslednji ishod po ključu; briše se kad se ključ promeni ili ukloni. */
    val checks: Map<KeyKind, KeyCheckUi> = emptyMap(),
    /** „Remove“ (5.6): prvi OK traži potvrdu (dugme kaže „Confirm“), drugi OK briše. Fokus van dugmeta poništava. */
    val confirmRemove: KeyKind? = null,
) {
    fun copy(
        tmdbInput: String = this.tmdbInput,
        anthropicInput: String = this.anthropicInput,
        status: Map<KeyKind, KeyState> = this.status,
        saving: Boolean = this.saving,
        incomplete: Set<KeyKind> = this.incomplete,
        checks: Map<KeyKind, KeyCheckUi> = this.checks,
        confirmRemove: KeyKind? = this.confirmRemove,
    ) = KeysUiState(tmdbInput, anthropicInput, status, saving, incomplete, checks, confirmRemove)

    val canSave: Boolean get() = !saving && (tmdbInput.isNotBlank() || anthropicInput.isNotBlank())

    override fun toString(): String =
        "KeysUiState(status=$status, saving=$saving, incomplete=$incomplete, checks=$checks, confirmRemove=$confirmRemove)"
}

/** Stanje dugmeta „Check“ za jedan ključ. */
sealed interface KeyCheckUi {
    data object Checking : KeyCheckUi
    data class Done(val result: KeyCheckResult) : KeyCheckUi
}

/** Ekran Keys (AD-1): čuva se samo kroz KeyStorePort; prikazuju se najviše poslednja 4 znaka. */
class KeysViewModel(
    private val keyStore: KeyStorePort,
    testScope: CoroutineScope? = null,
    /** TMDB „Check“: `GET /3/configuration` (TmdbKeyCheckPort); null = dugme ne radi ništa (testovi bez mreže). */
    private val checkTmdb: (suspend () -> AppResult<Unit>)? = null,
    /** Claude „Check“: samo kroz GuardedClaude.checkKey (SpendGuard, NFR-4). */
    private val checkClaude: (suspend () -> AppResult<Unit>)? = null,
) : ScreenViewModel(testScope) {

    private val _state = MutableStateFlow(KeysUiState())
    val state: StateFlow<KeysUiState> = _state.asStateFlow()

    init {
        for (kind in KeyKind.entries) {
            scope.launch { keyStore.state(kind).collect { s -> _state.update { it.copy(status = it.status + (kind to s)) } } }
        }
    }

    fun onInput(which: KeyKind, text: String) {
        val clean = text.trim().take(MAX_KEY)
        _state.update {
            val next = if (which == KeyKind.TMDB) it.copy(tmdbInput = clean) else it.copy(anthropicInput = clean)
            next.copy(incomplete = next.incomplete - which, checks = next.checks - which)
        }
    }

    /**
     * „Check“ (5.6, priče 2.1 i 2.3): jedan poziv sa sačuvanim ključem. Ishod: OK, Rejected, mreža, servis ili
     * (samo Claude) limit Off / dostignut. Dok traje, drugi OK na isto dugme se zanemaruje.
     */
    fun check(which: KeyKind) {
        val checker = (if (which == KeyKind.TMDB) checkTmdb else checkClaude) ?: return
        if (_state.value.checks[which] == KeyCheckUi.Checking) return
        _state.update { it.copy(checks = it.checks + (which to KeyCheckUi.Checking), confirmRemove = null) }
        scope.launch {
            val result = try {
                KeyCheckResult.from(checker())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // AD-10: izuzetak ne bi smeo da izađe iz adaptera; poruka se ne čita (može da nosi ključ).
                KeyCheckResult.SERVICE
            }
            // N2 (Recenzent): ključ koji radi više nije „Rejected“ (ekran nikad ne pokazuje Rejected i „key works“ zajedno).
            if (result == KeyCheckResult.OK) keyStore.clearRejected(which)
            _state.update { s ->
                if (s.checks[which] == KeyCheckUi.Checking) s.copy(checks = s.checks + (which to KeyCheckUi.Done(result))) else s
            }
        }
    }

    private var confirmJob: Job? = null

    /**
     * „Remove“ (5.6): prvi poziv traži potvrdu, drugi briše ključ iz šifrovanog skladišta (stanje „Not set“).
     * Potvrda ističe posle [CONFIRM_MS] (Recenzent M1): kasniji OK samo ponovo traži potvrdu.
     */
    fun remove(which: KeyKind) {
        confirmJob?.cancel()
        confirmJob = null
        if (_state.value.confirmRemove != which) {
            _state.update { it.copy(confirmRemove = which) }
            confirmJob = scope.launch {
                delay(CONFIRM_MS)
                _state.update { s -> if (s.confirmRemove == which) s.copy(confirmRemove = null) else s }
            }
            return
        }
        _state.update { s ->
            val cleared = if (which == KeyKind.TMDB) s.copy(tmdbInput = "") else s.copy(anthropicInput = "")
            cleared.copy(confirmRemove = null, checks = s.checks - which, incomplete = s.incomplete - which)
        }
        scope.launch { keyStore.remove(which) }
    }

    /** Fokus nije na naoružanom dugmetu „Confirm“ (ni na Remove drugog ključa): brisanje se ne potvrđuje. */
    fun cancelRemove() {
        confirmJob?.cancel()
        confirmJob = null
        if (_state.value.confirmRemove != null) _state.update { it.copy(confirmRemove = null) }
    }

    /**
     * Čuva samo ključeve koji imaju oblik ključa (KeyShape, #200). Nepotpun ključ se ne čuva: polje se prazni
     * i ispod njega stoji „Key looks incomplete. Paste it again.“ Ispravan drugi ključ se ipak čuva.
     */
    fun save() {
        val s = _state.value
        if (!s.canSave) return
        val inputs = mapOf(KeyKind.TMDB to s.tmdbInput, KeyKind.ANTHROPIC to s.anthropicInput).filterValues { it.isNotBlank() }
        val bad = inputs.filter { (kind, value) -> !KeyShape.looksComplete(kind, value) }.keys
        val good = inputs - bad
        _state.update { it.copy(saving = good.isNotEmpty(), incomplete = bad) }
        if (good.isEmpty()) {
            _state.update { it.copy(tmdbInput = "", anthropicInput = "") }
            return
        }
        scope.launch {
            try {
                _state.update { st -> st.copy(checks = st.checks - good.keys) }
                good.forEach { (kind, value) -> keyStore.save(kind, value) }
            } finally {
                _state.update { it.copy(tmdbInput = "", anthropicInput = "", saving = false) }
            }
        }
    }

    companion object {
        const val MAX_KEY = 512

        /** Koliko dugo „Confirm“ čeka drugi OK (Recenzent M1). */
        const val CONFIRM_MS = 3_000L
    }
}
