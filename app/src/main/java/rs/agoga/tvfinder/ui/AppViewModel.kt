package rs.agoga.tvfinder.ui

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Ekrani aplikacije (AD-11). U 0.3 samo ekran za probu i drugi ekran na koji se sa njega ide. */
sealed interface Screen {
    /** Ekran za probu iz 0.3: dva dugmeta i dve kartice. */
    data object Showcase : Screen

    /** Drugi ekran na steku; [item] je ključ elementa sa kog se došlo. */
    data class ShowcaseDetail(val item: String) : Screen
}

/** Ekran na steku i ključ elementa koji je na njemu poslednji imao fokus (UX-DR5). */
data class BackStackEntry(val screen: Screen, val focusKey: String? = null)

/**
 * Navigacija stekom bez navigation biblioteke (AD-11). Stek nikad nije prazan: koren je
 * [Screen.Showcase] dok priča 2.2 ne uvede E1. Back skida jedan ekran; na korenu Back ne radi
 * ništa ovde i ide sistemu (izlaz bez dijaloga, UX-DR4).
 */
class AppViewModel(root: Screen = Screen.Showcase) : ViewModel() {

    private val _stack = MutableStateFlow(listOf(BackStackEntry(root)))
    val stack: StateFlow<List<BackStackEntry>> = _stack.asStateFlow()

    val current: BackStackEntry get() = _stack.value.last()

    val canGoBack: Boolean get() = _stack.value.size > 1

    /** Pamti element u fokusu na ekranu na vrhu steka. */
    fun rememberFocus(key: String) {
        _stack.update { it.dropLast(1) + it.last().copy(focusKey = key) }
    }

    /** Otvara [screen]; ekran sa kog se ide pamti [fromFocus], da Back vrati fokus tačno tu. */
    fun navigate(screen: Screen, fromFocus: String) {
        _stack.update { it.dropLast(1) + it.last().copy(focusKey = fromFocus) + BackStackEntry(screen) }
    }

    /** Jedan korak nazad. Vraća false na korenu (tada Back pripada sistemu). */
    fun back(): Boolean {
        if (!canGoBack) return false
        _stack.update { it.dropLast(1) }
        return true
    }
}
