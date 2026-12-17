package rs.agoga.tvfinder

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Priča 0.1b: odluka o splashu (vreme od prvog kadra, sačuvano stanje, tasteri) na JVM-u.
 * Compose test sat iz kriterijuma prihvatanja traži compose ui-test, a nova zavisnost nije dozvoljena
 * (Boby); zato je odluka izdvojena u SplashTiming, a izgled na TV-u proverava Boby snimkom.
 */
class SplashTimingTest {

    @Test
    fun constantsAre500And200() {
        assertEquals(500L, SPLASH_VISIBLE_MS)
        assertEquals(200L, SPLASH_FADE_MS)
        assertEquals(700L, SplashTiming.TOTAL_MS)
    }

    @Test
    fun visibleAndOpaqueAt0And499() {
        for (ms in listOf(0L, 1L, 250L, 499L, 500L)) {
            assertTrue("vidljiv na $ms ms", SplashTiming.isVisible(ms))
            assertEquals("pun na $ms ms", 1f, SplashTiming.alpha(ms), 0f)
        }
    }

    @Test
    fun fadesLinearlyFrom500To700() {
        assertEquals(0.75f, SplashTiming.alpha(550), 1e-6f)
        assertEquals(0.5f, SplashTiming.alpha(600), 1e-6f)
        assertEquals(0.25f, SplashTiming.alpha(650), 1e-6f)
        assertEquals(0.005f, SplashTiming.alpha(699), 1e-6f)
        assertTrue("tokom prelaza još postoji", SplashTiming.isVisible(699))
        var previous = 1f
        for (ms in 500L..700L) {
            val alpha = SplashTiming.alpha(ms)
            assertTrue("providnost ne raste ($ms ms)", alpha <= previous)
            previous = alpha
        }
    }

    @Test
    fun goneAt700AndAfter() {
        for (ms in listOf(700L, 701L, 1_000L, 60_000L)) {
            assertFalse("nema ga na $ms ms", SplashTiming.isVisible(ms))
            assertEquals(0f, SplashTiming.alpha(ms), 0f)
        }
    }

    @Test
    fun shownOnlyWithoutSavedStateAndOnlyOnce() {
        assertTrue("hladan start", SplashTiming.shouldShow(restored = false, alreadyStarted = false))
        assertFalse("Activity iz sačuvanog stanja", SplashTiming.shouldShow(restored = true, alreadyStarted = false))
        assertFalse("posle promene konfiguracije", SplashTiming.shouldShow(restored = true, alreadyStarted = true))
        assertFalse("već započet", SplashTiming.shouldShow(restored = false, alreadyStarted = true))
    }

    @Test
    fun okAndDpadSwallowedWhileSplashActive() {
        val keys = listOf(
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        )
        for (key in keys) {
            assertTrue("taster $key se guta tokom splasha", SplashTiming.swallowsKey(key, splashActive = true))
            assertFalse("taster $key prolazi posle splasha", SplashTiming.swallowsKey(key, splashActive = false))
        }
    }

    @Test
    fun backAndVolumeNeverSwallowed() {
        for (key in listOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN)) {
            assertFalse("taster $key prolazi i tokom splasha", SplashTiming.swallowsKey(key, splashActive = true))
        }
    }
}
