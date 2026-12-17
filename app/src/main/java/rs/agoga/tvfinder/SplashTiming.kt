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
     * Prikazuje se samo kad Activity nastane bez sačuvanog stanja. Posle promene konfiguracije
     * ili ponovnog pravljenja Activity Android uvek predaje sačuvano stanje (`restored == true`),
     * pa je to „podatak da je splash prikazan“ koji preživljava promenu konfiguracije
     * (ekvivalent `rememberSaveable` iz kriterijuma; poseban `rememberSaveable` nikad nije menjao odluku, pregled N3).
     */
    fun shouldShow(restored: Boolean): Boolean = !restored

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

    /**
     * Odluka iz MainActivity.dispatchKeyEvent (Murat #178 Q1, Boby #181): progutan taster se NIKAD ne
     * prosleđuje; [forward] (u aplikaciji `super.dispatchKeyEvent(event)`) se zove samo za ostale,
     * i to tek posle odluke. JVM test broji pozive [forward].
     */
    fun dispatchKey(keyCode: Int, splashActive: Boolean, forward: () -> Boolean): Boolean =
        if (swallowsKey(keyCode, splashActive)) true else forward()
}

/**
 * Petlja splasha, izdvojena iz SplashHost da se proverava JVM testom sa lažnim satom (pregled M1).
 * [nextFrameMs] čeka sledeći kadar i vraća njegovo vreme (u aplikaciji `withFrameMillis { it }`).
 * Vreme se meri od prvog kadra koji [nextFrameMs] vrati, ne od onCreate. [setActive] se zove
 * tačno dvaput: `true` na početku i `false` na kraju, i kad se korutina otkaže (pregled N1),
 * da gutanje D-pada i OK nikad ne ostane uključeno.
 */
suspend fun runSplash(
    nextFrameMs: suspend () -> Long,
    setElapsed: (Long) -> Unit,
    setActive: (Boolean) -> Unit,
) {
    setActive(true)
    try {
        val firstFrameMs = nextFrameMs()
        var elapsedMs = 0L
        while (SplashTiming.isVisible(elapsedMs)) {
            elapsedMs = nextFrameMs() - firstFrameMs
            setElapsed(elapsedMs)
        }
    } finally {
        setActive(false)
    }
}
