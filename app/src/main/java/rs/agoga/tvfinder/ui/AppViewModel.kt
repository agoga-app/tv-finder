package rs.agoga.tvfinder.ui

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.ui.search.SearchFocus

/** Ekrani aplikacije (AD-11, EXPERIENCE.md). */
sealed interface Screen {
    /** E1, koren. */
    data object Search : Screen

    /** E2; [card] je ono što je bilo na kartici, da se ekran otvori odmah (EXPERIENCE.md, Čekanje). */
    data class Title(val card: TitleCard) : Screen

    /** E3: usluga se otvara na početnom ekranu, Aleksandar vidi koji naziv da potraži. */
    data class SearchInApp(val service: ServiceId, val title: String, val originalTitle: String?, val yearAndType: String) : Screen

    /** E4. */
    data object Settings : Screen

    /** Unos ključeva (AD-1), ulaz iz Settings i iz poruke na E1. */
    data object Keys : Screen
}

/** Ekran na steku, ključ elementa koji je na njemu poslednji imao fokus (UX-DR5) i [id] za njegov ViewModelStore. */
data class BackStackEntry(val screen: Screen, val focusKey: String? = null, val id: Long = 0)

/**
 * Navigacija stekom bez navigation biblioteke (AD-11). Stek nikad nije prazan: koren je E1 Search.
 * Back skida jedan ekran; na korenu Back ne radi ništa ovde i ide sistemu (izlaz bez dijaloga, UX-DR4).
 */
class AppViewModel(root: Screen = Screen.Search) : ViewModel() {

    private var nextId = 1L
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
        _stack.update { it.dropLast(1) + it.last().copy(focusKey = fromFocus) + BackStackEntry(screen, id = nextId++) }
    }

    private val _similarRequest = MutableStateFlow<TitleCard?>(null)

    /** Priča 2.8: naslov za koji E1 treba da potraži „Similar“ (E2 „Find something similar“); E1 ga troši. */
    val similarRequest: StateFlow<TitleCard?> = _similarRequest.asStateFlow()

    /** E2 -> E1: skida ekrane do korena (E1) i ostavlja zahtev za „Similar“. */
    fun findSimilar(card: TitleCard) {
        // N5 (pregled 2.8): na E1 fokus ide u polje upita (zapamćena kartica sa E2 više ne postoji).
        _stack.update { listOf(it.first().copy(focusKey = SearchFocus.QUERY)) }
        _similarRequest.value = card
    }

    fun similarConsumed() {
        _similarRequest.value = null
    }

    /** Jedan korak nazad. Vraća false na korenu (tada Back pripada sistemu). */
    fun back(): Boolean {
        if (!canGoBack) return false
        _stack.update { it.dropLast(1) }
        return true
    }
}
