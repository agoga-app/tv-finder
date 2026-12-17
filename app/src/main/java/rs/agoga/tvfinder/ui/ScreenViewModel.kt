package rs.agoga.tvfinder.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope

/**
 * ViewModel jednog ekrana (AD-11): živi dok je ekran na steku (AppRoot čisti njegov ViewModelStore kad se
 * ekran skine). [testScope] postoji samo za JVM testove, da ne treba Dispatchers.Main.
 */
abstract class ScreenViewModel(private val testScope: CoroutineScope? = null) : ViewModel() {
    protected val scope: CoroutineScope get() = testScope ?: viewModelScope
}
