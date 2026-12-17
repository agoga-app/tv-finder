package rs.agoga.tvfinder

import android.view.KeyEvent

/**
 * Priča 0.1b: splash u aplikaciji (BRAND.md „Splash“, sloj 2). Jedino mesto za trajanja.
 * Ako Aleksandar posle gledanja na TV-u traži drugo trajanje, menja se samo broj ovde.
 */
const val SPLASH_VISIBLE_MS = 500L
const val SPLASH_FADE_MS = 200L

/**
 * Čista odluka o splashu, bez Androida i Compose-a, da se proverava JVM testovima.
 * `elapsedMs` se meri od prvog iscrtanog kadra splasha (ne od onCreate).
 */
object SplashTiming {

    /** Ukupno trajanje: vidljiv deo + prelaz (oko 700 ms). */
    const val TOTAL_MS: Long = SPLASH_VISIBLE_MS + SPLASH_FADE_MS

    /**
     * Prikazuje se samo kad Activity nastane bez sačuvanog stanja i splash još nije započet
     * u ovoj Activity (podatak „započet“ se čuva kroz promenu konfiguracije).
     */
    fun shouldShow(restored: Boolean, alreadyStarted: Boolean): Boolean = !restored && !alreadyStarted

    /** Providnost splasha: 1 do SPLASH_VISIBLE_MS, zatim linearno do 0 za SPLASH_FADE_MS. */
    fun alpha(elapsedMs: Long): Float = when {
        elapsedMs <= SPLASH_VISIBLE_MS -> 1f
        elapsedMs >= TOTAL_MS -> 0f
        else -> 1f - (elapsedMs - SPLASH_VISIBLE_MS).toFloat() / SPLASH_FADE_MS
    }

    /** Splash (sa prelazom) postoji dok ne prođe ukupno trajanje. */
    fun isVisible(elapsedMs: Long): Boolean = elapsedMs < TOTAL_MS

    /** Tasteri koje splash guta: D-pad i OK. Back i ostali (jačina zvuka, mediji) prolaze. */
    private val swallowedKeys = setOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_DPAD_UP_LEFT,
        KeyEvent.KEYCODE_DPAD_UP_RIGHT,
        KeyEvent.KEYCODE_DPAD_DOWN_LEFT,
        KeyEvent.KEYCODE_DPAD_DOWN_RIGHT,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A,
    )

    /**
     * Da li se taster (i pritisak i otpuštanje) guta: samo D-pad i OK, i samo dok splash postoji.
     * Back se nikad ne guta, pa zatvara aplikaciju odmah, bez čekanja splasha.
     */
    fun swallowsKey(keyCode: Int, splashActive: Boolean): Boolean = splashActive && keyCode in swallowedKeys
}
