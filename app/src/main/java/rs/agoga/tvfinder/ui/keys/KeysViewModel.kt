package rs.agoga.tvfinder.ui.keys

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rs.agoga.tvfinder.domain.model.KeyKind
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
) {
    fun copy(
        tmdbInput: String = this.tmdbInput,
        anthropicInput: String = this.anthropicInput,
        status: Map<KeyKind, KeyState> = this.status,
        saving: Boolean = this.saving,
    ) = KeysUiState(tmdbInput, anthropicInput, status, saving)

    val canSave: Boolean get() = !saving && (tmdbInput.isNotBlank() || anthropicInput.isNotBlank())

    override fun toString(): String = "KeysUiState(status=$status, saving=$saving)"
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
        _state.update { if (which == KeyKind.TMDB) it.copy(tmdbInput = clean) else it.copy(anthropicInput = clean) }
    }

    fun save() {
        val s = _state.value
        if (!s.canSave) return
        _state.update { it.copy(saving = true) }
        scope.launch {
            try {
                if (s.tmdbInput.isNotBlank()) keyStore.save(KeyKind.TMDB, s.tmdbInput)
                if (s.anthropicInput.isNotBlank()) keyStore.save(KeyKind.ANTHROPIC, s.anthropicInput)
            } finally {
                _state.update { it.copy(tmdbInput = "", anthropicInput = "", saving = false) }
            }
        }
    }

    companion object {
        const val MAX_KEY = 512
    }
}
