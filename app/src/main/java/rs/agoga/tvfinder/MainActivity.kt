package rs.agoga.tvfinder

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import rs.agoga.tvfinder.ui.AppRoot
import rs.agoga.tvfinder.ui.AppViewModel
import rs.agoga.tvfinder.ui.LocalUiDeps
import rs.agoga.tvfinder.ui.UiDeps
import androidx.compose.runtime.CompositionLocalProvider
import rs.agoga.tvfinder.ui.theme.TvFinderTheme

/**
 * Jedina Activity (AD-11). Od 0.3 crta AppRoot (stek ekrana iz AppViewModel-a) u temi iz DESIGN.md.
 * Tamna šema (pozadina {colors.bg}) je sada u ui/theme/Theme.kt; posle crnog splasha nema belog bleska.
 */
class MainActivity : ComponentActivity() {

    /**
     * Dok traje splash (0.1b, animiran od 4.6, sa prelazom), D-pad i OK se ne prosleđuju prvom ekranu.
     * Compose stanje, pa AppRoot zna kad splash nestane i tek tada daje početni fokus (Recenzent, 0.1b).
     */
    private var splashActive by mutableStateOf(false)

    /** Priča 4.6: OK tokom splasha ga preskače; SplashHost to čita na sledećem kadru. */
    private var splashSkipped by mutableStateOf(false)

    /** Gutanje D-pada i OK tokom splasha, i otpuštanja OK koji ga je preskočio (pod JVM testom). */
    private val splashKeys = SplashKeyGate(onSkip = { splashSkipped = true })

    /**
     * Zvuk splasha 4.6 (BRAND.md „Zvuk splasha (4.6)“): postoji samo kad se splash prikazuje (bez sačuvanog
     * stanja). Kreće na prvom kadru, utišava se na kraju splasha (i na OK), oslobađa se kad Activity stane.
     */
    private var splashSound: SplashSoundPlayer? = null

    private fun stopSplashSound(fade: Boolean) {
        splashSound?.let { if (fade) it.fadeOutAndRelease() else it.release() }
        splashSound = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Sistemski splash (priča 0.1a, sloj 1) je početna tema iz manifesta; glavna tema se vraća
        // pre super.onCreate. Bez core-splashscreen biblioteke. Splash koji se na TV-u zaista vidi
        // je Compose splash iz priče 0.1b (SplashHost), samo kad nema sačuvanog stanja.
        setTheme(R.style.Theme_TvFinder)
        super.onCreate(savedInstanceState)
        val restored = savedInstanceState != null
        splashActive = !restored
        if (!restored) splashSound = SplashSoundPlayer()
        val appViewModel = ViewModelProvider(this, viewModelFactory { initializer { AppViewModel() } })[AppViewModel::class.java]
        val deps = UiDeps.from((application as TvFinderApp).container)
        setContent {
            TvFinderTheme {
                SplashHost(restored = restored, skipRequested = { splashSkipped },
                    onSplashActive = { active ->
                        splashActive = active
                        if (!active) stopSplashSound(fade = true)
                    },
                    onFirstFrame = { splashSound?.start() },
                ) {
                    CompositionLocalProvider(LocalUiDeps provides deps) {
                        AppRoot(viewModel = appViewModel, splashActive = splashActive)
                    }
                }
            }
        }
    }

    /** AD-8: instalirane usluge se proveravaju pri svakom povratku u aplikaciju. */
    override fun onResume() {
        super.onResume()
        (application as TvFinderApp).container.installedApps.refresh()
    }

    /** Zvuk splasha ne sme da nadživi Activity (Home, Back ili druga aplikacija preko nje). */
    override fun onStop() {
        stopSplashSound(fade = false)
        // N4 (c): QR server ne radi dok je aplikacija u pozadini; SearchViewModel zatvara QR na onClosed.
        (application as TvFinderApp).container.phoneInput.closeOpen()
        super.onStop()
    }

    // Odluka je u SplashKeyGate.dispatch (pod JVM testom): super se zove samo za taster koji se ne guta.
    // Back nije u skupu koji se guta, pa ga splash nikad ne zadržava.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        splashKeys.dispatch(event.keyCode, event.action == KeyEvent.ACTION_DOWN, event.repeatCount, splashActive) { super.dispatchKeyEvent(event) }
}
