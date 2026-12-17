package rs.agoga.tvfinder.ui.keys

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
) {
    fun copy(
        tmdbInput: String = this.tmdbInput,
        anthropicInput: String = this.anthropicInput,
        status: Map<KeyKind, KeyState> = this.status,
        saving: Boolean = this.saving,
        incomplete: Set<KeyKind> = this.incomplete,
    ) = KeysUiState(tmdbInput, anthropicInput, status, saving, incomplete)

    val canSave: Boolean get() = !saving && (tmdbInput.isNotBlank() || anthropicInput.isNotBlank())

    override fun toString(): String = "KeysUiState(status=$status, saving=$saving, incomplete=$incomplete)"
}

/** Ekran Keys (AD-1): čuva se samo kroz KeyStorePort; prikazuju se najviše poslednja 4 znaka. */
class KeysViewModel(
    private val keyStore: KeyStorePort,
    testScope: CoroutineScope? = null,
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
            next.copy(incomplete = next.incomplete - which)
        }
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
                good.forEach { (kind, value) -> keyStore.save(kind, value) }
            } finally {
                _state.update { it.copy(tmdbInput = "", anthropicInput = "", saving = false) }
            }
        }
    }

    companion object {
        const val MAX_KEY = 512
    }
}
