package rs.agoga.tvfinder

import android.view.KeyEvent
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing

/*
 * Priča 4.6: animirani splash (BRAND.md „Animirani splash (4.6)“, sloj 2), zamenjuje mirni znak iz 0.1b.
 * Jedino mesto za trajanja. Ukupno 4000 ms po Aleksandrovoj odluci #206. Ako on posle gledanja na TV-u
 * traži drugi ritam, menjaju se samo brojevi ovde. Sve se meri od prvog iscrtanog kadra splasha.
 */

/** Ukupno trajanje splasha (posle njega splasha nema). */
const val SPLASH_TOTAL_MS = 4000L

/** Obris kacige (štitnici, kupola). */
const val SPLASH_SHELL_START_MS = 100L
const val SPLASH_SHELL_END_MS = 1500L

/** Unutrašnji i spoljni luk perjanice. */
const val SPLASH_CREST_START_MS = 300L
const val SPLASH_CREST_END_MS = 1600L

/** Oko, obrva, slepoočnica, obraz. */
const val SPLASH_DETAIL_START_MS = 800L
const val SPLASH_DETAIL_END_MS = 1750L

/** Vlasi perjanice, jedna za drugom. */
const val SPLASH_HAIR_START_MS = 1100L
const val SPLASH_HAIR_END_MS = 1900L

/** Znak AGOGA se otkriva maskom sleva nadesno. */
const val SPLASH_WORDMARK_START_MS = 1800L
const val SPLASH_WORDMARK_END_MS = 2800L

/** Jedan zlatni odsjaj preko slova. */
const val SPLASH_GLINT_START_MS = 2400L
const val SPLASH_GLINT_END_MS = 3100L

/** Nestajanje u aplikaciju; od kraja znaka do ovde je mirno držanje (2800–3500). */
const val SPLASH_FADE_START_MS = 3500L

/**
 * Čista odluka o splashu, bez Androida i Compose UI-ja, da se proverava JVM testovima.
 * Krive su Compose `Easing` (čista matematika). `elapsedMs` se meri od prvog iscrtanog kadra splasha.
 */
object SplashTiming {

    const val TOTAL_MS: Long = SPLASH_TOTAL_MS

    /** Početna razmera „kamere“; približava se do 1 do početka nestajanja. */
    const val CAMERA_START_SCALE = 0.96f

    /** Prikazuje se samo kad Activity nastane bez sačuvanog stanja (nepromenjeno iz 0.1b). */
    fun shouldShow(restored: Boolean): Boolean = !restored

    /** Napredak 0..1 u prozoru [startMs, endMs] uz krivu [easing]. */
    fun progress(elapsedMs: Long, startMs: Long, endMs: Long, easing: Easing = LinearEasing): Float = when {
        elapsedMs <= startMs -> 0f
        elapsedMs >= endMs -> 1f
        else -> easing.transform((elapsedMs - startMs).toFloat() / (endMs - startMs))
    }

    /** Koliko je iscrtan potez date grupe (0..1). */
    fun strokeProgress(group: SplashHelmet.Group, elapsedMs: Long): Float = when (group) {
        SplashHelmet.Group.SHELL -> progress(elapsedMs, SPLASH_SHELL_START_MS, SPLASH_SHELL_END_MS, FastOutSlowInEasing)
        SplashHelmet.Group.CREST -> progress(elapsedMs, SPLASH_CREST_START_MS, SPLASH_CREST_END_MS, FastOutSlowInEasing)
        SplashHelmet.Group.DETAIL -> progress(elapsedMs, SPLASH_DETAIL_START_MS, SPLASH_DETAIL_END_MS, FastOutSlowInEasing)
    }

    /** Vlas [index] od [count]: kreću redom, svaka traje 30 % prozora, poslednja završava tačno na kraju. */
    fun hairProgress(index: Int, count: Int, elapsedMs: Long): Float {
        val t = progress(elapsedMs, SPLASH_HAIR_START_MS, SPLASH_HAIR_END_MS)
        val start = if (count <= 1) 0f else 0.7f * index / (count - 1)
        return ((t - start) / 0.3f).coerceIn(0f, 1f)
    }

    /** Koliko je znak AGOGA otkriven (0..1), sporo na kraju. */
    fun wordmarkReveal(elapsedMs: Long): Float =
        progress(elapsedMs, SPLASH_WORDMARK_START_MS, SPLASH_WORDMARK_END_MS, LinearOutSlowInEasing)

    /** Položaj zlatnog odsjaja preko slova (0..1), ili null kad ga nema. */
    fun glint(elapsedMs: Long): Float? =
        if (elapsedMs <= SPLASH_GLINT_START_MS || elapsedMs >= SPLASH_GLINT_END_MS) null
        else progress(elapsedMs, SPLASH_GLINT_START_MS, SPLASH_GLINT_END_MS, FastOutSlowInEasing)

    /** Sporo približavanje celog kadra: CAMERA_START_SCALE → 1 do početka nestajanja. */
    fun cameraScale(elapsedMs: Long): Float =
        CAMERA_START_SCALE + (1f - CAMERA_START_SCALE) * progress(elapsedMs, 0L, SPLASH_FADE_START_MS, FastOutSlowInEasing)

    /** Providnost celog sloja: 1 do SPLASH_FADE_START_MS, zatim linearno do 0 na SPLASH_TOTAL_MS. */
    fun alpha(elapsedMs: Long): Float = 1f - progress(elapsedMs, SPLASH_FADE_START_MS, SPLASH_TOTAL_MS)

    /** Splash postoji dok ne prođe ukupno trajanje. */
    fun isVisible(elapsedMs: Long): Boolean = elapsedMs < TOTAL_MS

    /** OK na daljinskom: preskače splash (4.6). */
    private val skipKeys = setOf(
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A,
    )

    /** Tasteri koje splash guta: D-pad i OK. Back i ostali (jačina zvuka, mediji) prolaze. */
    private val swallowedKeys = skipKeys + setOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_UP_LEFT,
        KeyEvent.KEYCODE_DPAD_UP_RIGHT,
        KeyEvent.KEYCODE_DPAD_DOWN_LEFT,
        KeyEvent.KEYCODE_DPAD_DOWN_RIGHT,
    )

    /** Da li se taster guta: samo D-pad i OK, i samo dok splash postoji. Back nikad. */
    fun swallowsKey(keyCode: Int, splashActive: Boolean): Boolean = splashActive && keyCode in swallowedKeys

    /** Da li pritisak ovog tastera tokom splasha preskače splash (samo OK). */
    fun skipsSplash(keyCode: Int): Boolean = keyCode in skipKeys
}

/**
 * Odluka iz MainActivity.dispatchKeyEvent (pod JVM testom). Tokom splasha D-pad i OK se gutaju, a pritisak
 * OK zove [onSkip]. Taster čiji je pritisak progutan ostaje „zadržan“: njegova ponavljanja i otpuštanje
 * posle kraja splasha se takođe gutaju, pa OK koji je preskočio splash ne aktivira ništa na prvom ekranu.
 * [forward] (u aplikaciji `super.dispatchKeyEvent(event)`) se zove samo za taster koji se ne guta.
 */
class SplashKeyGate(private val onSkip: () -> Unit) {

    private val held = mutableSetOf<Int>()

    fun dispatch(keyCode: Int, isDown: Boolean, repeatCount: Int, splashActive: Boolean, forward: () -> Boolean): Boolean {
        if (SplashTiming.swallowsKey(keyCode, splashActive)) {
            if (isDown) held += keyCode else held -= keyCode
            if (isDown && repeatCount == 0 && SplashTiming.skipsSplash(keyCode)) onSkip()
            return true
        }
        if (keyCode in held) {
            // Nov pritisak posle splasha (bez ponavljanja) znači da je otpuštanje propušteno: ne gutamo ga.
            if (isDown && repeatCount == 0) {
                held -= keyCode
            } else {
                if (!isDown) held -= keyCode
                return true
            }
        }
        return forward()
    }
}

/**
 * Petlja splasha sa ubačenim satom kadrova (u aplikaciji `withFrameMillis { it }`), pod JVM testom.
 * Vreme se meri od prvog kadra. [skipRequested] se proverava na svakom kadru: kad je true, taj kadar
 * je kraj (elapsed = SPLASH_TOTAL_MS). [setActive] se zove tačno dvaput: `true` na početku i `false`
 * na kraju, i kad se korutina otkaže, da gutanje D-pada i OK nikad ne ostane uključeno.
 * [onFirstFrame] se zove jednom, na prvom kadru (elapsed = 0): tu kreće zvuk splasha (BRAND.md „Zvuk splasha (4.6)“).
 */
suspend fun runSplash(
    nextFrameMs: suspend () -> Long,
    setElapsed: (Long) -> Unit,
    setActive: (Boolean) -> Unit,
    skipRequested: () -> Boolean = { false },
    onFirstFrame: () -> Unit = {},
) {
    setActive(true)
    try {
        val firstFrameMs = nextFrameMs()
        onFirstFrame()
        var elapsedMs = 0L
        while (SplashTiming.isVisible(elapsedMs)) {
            val frameMs = nextFrameMs()
            elapsedMs = if (skipRequested()) SPLASH_TOTAL_MS else frameMs - firstFrameMs
            setElapsed(elapsedMs)
        }
    } finally {
        setActive(false)
    }
}
