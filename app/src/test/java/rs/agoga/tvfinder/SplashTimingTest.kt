package rs.agoga.tvfinder

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Priča 4.6 (zamenjuje vreme iz 0.1b): tok animiranog splasha, sačuvano stanje i tasteri na JVM-u.
 * Vreme se meri od prvog kadra; izgled na TV-u proverava Boby snimkom.
 */
class SplashTimingTest {

    @Test
    fun story46_totalIsFourSecondsAndPhasesAreOrdered() {
        // Aleksandar #206: ukupno 4 s; kaciga oko 1,8 s, znak 1,0 s, držanje 0,7 s, nestajanje 0,5 s.
        assertEquals(4_000L, SPLASH_TOTAL_MS)
        assertEquals(SPLASH_TOTAL_MS, SplashTiming.TOTAL_MS)
        assertEquals(1_800L, SPLASH_HAIR_END_MS - SPLASH_SHELL_START_MS)
        assertEquals(1_000L, SPLASH_WORDMARK_END_MS - SPLASH_WORDMARK_START_MS)
        assertEquals(700L, SPLASH_FADE_START_MS - SPLASH_WORDMARK_END_MS)
        assertEquals(500L, SPLASH_TOTAL_MS - SPLASH_FADE_START_MS)
        val ordered = listOf(
            0L, SPLASH_SHELL_START_MS, SPLASH_CREST_START_MS, SPLASH_DETAIL_START_MS, SPLASH_HAIR_START_MS,
            SPLASH_HAIR_END_MS, SPLASH_WORDMARK_END_MS, SPLASH_FADE_START_MS, SPLASH_TOTAL_MS,
        )
        assertEquals("faze idu redom", ordered.sorted(), ordered)
        for ((start, end) in listOf(
            SPLASH_SHELL_START_MS to SPLASH_SHELL_END_MS, SPLASH_CREST_START_MS to SPLASH_CREST_END_MS,
            SPLASH_DETAIL_START_MS to SPLASH_DETAIL_END_MS, SPLASH_HAIR_START_MS to SPLASH_HAIR_END_MS,
            SPLASH_WORDMARK_START_MS to SPLASH_WORDMARK_END_MS, SPLASH_GLINT_START_MS to SPLASH_GLINT_END_MS,
        )) {
            assertTrue("$start < $end", start < end)
            assertTrue("faza završava pre nestajanja", end <= SPLASH_FADE_START_MS)
        }
        assertTrue("odsjaj počinje kad je znak već delom otkriven", SPLASH_GLINT_START_MS > SPLASH_WORDMARK_START_MS)
    }

    @Test
    fun story46_helmetDrawsThenWordmarkThenHold() {
        for (g in SplashHelmet.Group.entries) assertEquals("na 0 ms ništa", 0f, SplashTiming.strokeProgress(g, 0), 0f)
        assertEquals(0f, SplashTiming.wordmarkReveal(0), 0f)
        val mid = SplashTiming.strokeProgress(SplashHelmet.Group.SHELL, (SPLASH_SHELL_START_MS + SPLASH_SHELL_END_MS) / 2)
        assertTrue("obris se crta postepeno ($mid)", mid > 0f && mid < 1f)
        for (g in SplashHelmet.Group.entries) assertEquals("kaciga gotova do $SPLASH_HAIR_END_MS", 1f, SplashTiming.strokeProgress(g, SPLASH_HAIR_END_MS), 0f)
        for (i in 0 until SplashHelmet.HAIR_COUNT) {
            assertEquals("vlas $i pre početka", 0f, SplashTiming.hairProgress(i, SplashHelmet.HAIR_COUNT, SPLASH_HAIR_START_MS), 0f)
            assertEquals("vlas $i na kraju", 1f, SplashTiming.hairProgress(i, SplashHelmet.HAIR_COUNT, SPLASH_HAIR_END_MS), 1e-6f)
        }
        val halfHair = (SPLASH_HAIR_START_MS + SPLASH_HAIR_END_MS) / 2
        assertTrue(
            "vlasi kreću redom",
            SplashTiming.hairProgress(0, SplashHelmet.HAIR_COUNT, halfHair) > SplashTiming.hairProgress(SplashHelmet.HAIR_COUNT - 1, SplashHelmet.HAIR_COUNT, halfHair),
        )
        assertEquals(0f, SplashTiming.wordmarkReveal(SPLASH_WORDMARK_START_MS), 0f)
        assertEquals(1f, SplashTiming.wordmarkReveal(SPLASH_WORDMARK_END_MS), 0f)
        var previous = 0f
        for (ms in SPLASH_WORDMARK_START_MS..SPLASH_WORDMARK_END_MS) {
            val r = SplashTiming.wordmarkReveal(ms)
            assertTrue("otkrivanje ne ide nazad ($ms ms)", r >= previous)
            previous = r
        }
        for (ms in listOf(SPLASH_WORDMARK_END_MS, SPLASH_FADE_START_MS)) {
            assertEquals("mirno držanje: pun kadar na $ms ms", 1f, SplashTiming.alpha(ms), 0f)
        }
    }

    @Test
    fun story46_singleGlintOnlyInItsWindow() {
        assertNull(SplashTiming.glint(SPLASH_GLINT_START_MS))
        assertNull(SplashTiming.glint(SPLASH_GLINT_END_MS))
        assertNull(SplashTiming.glint(SPLASH_FADE_START_MS))
        val g = SplashTiming.glint((SPLASH_GLINT_START_MS + SPLASH_GLINT_END_MS) / 2)
        assertNotNull(g)
        assertTrue(g!! > 0f && g < 1f)
    }

    @Test
    fun story46_cameraPushesInFrom096To1() {
        assertEquals(0.96f, SplashTiming.cameraScale(0), 1e-6f)
        assertEquals(1f, SplashTiming.cameraScale(SPLASH_FADE_START_MS), 1e-6f)
        assertEquals(1f, SplashTiming.cameraScale(SPLASH_TOTAL_MS), 1e-6f)
    }

    @Test
    fun story46_fadesLinearlyInLastHalfSecond() {
        for (ms in listOf(0L, 1L, 2_000L, SPLASH_FADE_START_MS)) {
            assertTrue("vidljiv na $ms ms", SplashTiming.isVisible(ms))
            assertEquals("pun na $ms ms", 1f, SplashTiming.alpha(ms), 0f)
        }
        assertEquals(0.5f, SplashTiming.alpha(SPLASH_FADE_START_MS + 250), 1e-6f)
        assertEquals(0.002f, SplashTiming.alpha(SPLASH_TOTAL_MS - 1), 1e-6f)
        assertTrue("tokom prelaza još postoji", SplashTiming.isVisible(SPLASH_TOTAL_MS - 1))
        var previous = 1f
        for (ms in SPLASH_FADE_START_MS..SPLASH_TOTAL_MS) {
            val alpha = SplashTiming.alpha(ms)
            assertTrue("providnost ne raste ($ms ms)", alpha <= previous)
            previous = alpha
        }
    }

    @Test
    fun story46_goneAtTotalAndAfter() {
        for (ms in listOf(SPLASH_TOTAL_MS, SPLASH_TOTAL_MS + 1, 60_000L)) {
            assertFalse("nema ga na $ms ms", SplashTiming.isVisible(ms))
            assertEquals(0f, SplashTiming.alpha(ms), 0f)
        }
    }

    @Test
    fun shownOnlyWithoutSavedState() {
        assertTrue("hladan start", SplashTiming.shouldShow(restored = false))
        assertFalse("Activity iz sačuvanog stanja, posle promene konfiguracije", SplashTiming.shouldShow(restored = true))
    }

    @Test
    fun story46_helmetGeometryInsideViewport() {
        val points = SplashHelmet.endPoints()
        assertTrue(points.isNotEmpty())
        for ((x, y) in points) {
            assertTrue("x=$x u okviru", x >= SplashHelmet.VIEW_LEFT && x <= SplashHelmet.VIEW_RIGHT)
            assertTrue("y=$y u okviru", y >= SplashHelmet.VIEW_TOP && y <= SplashHelmet.VIEW_BOTTOM)
        }
        assertEquals("svaki potez počinje pomeranjem pera", SplashHelmet.strokes.size, SplashHelmet.strokes.count { it.segs.first() is SplashHelmet.Seg.Move })
        assertEquals("svaka grupa ima potez", SplashHelmet.Group.entries.toSet(), SplashHelmet.strokes.map { it.group }.toSet())
        val shell = SplashHelmet.shell.segs
        assertEquals("obris je zatvoren", shell.first() as SplashHelmet.Seg.Move, (shell.last() as SplashHelmet.Seg.Cubic).let { SplashHelmet.Seg.Move(it.x, it.y) })
        assertTrue("kaciga je viša nego šira (profil sa perjanicom)", SplashHelmet.VIEW_HEIGHT > SplashHelmet.VIEW_WIDTH)
    }

    // ---- Tasteri (4.6): OK preskače, D-pad se guta, Back prolazi.

    private val ok = listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A)
    private val dpad = listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)

    @Test
    fun okAndDpadSwallowedWhileSplashActive() {
        for (key in ok + dpad) {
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

    @Test
    fun story46_okSkipsAndIsNeverForwarded() {
        for (key in ok) {
            var skips = 0
            var forwarded = 0
            val gate = SplashKeyGate(onSkip = { skips++ })
            assertTrue(gate.dispatch(key, isDown = true, repeatCount = 0, splashActive = true) { forwarded++; false })
            assertEquals("OK ($key) preskače", 1, skips)
            // Splash je nestao posle pritiska; ponavljanje i otpuštanje istog OK se i dalje gutaju.
            assertTrue(gate.dispatch(key, isDown = true, repeatCount = 1, splashActive = false) { forwarded++; false })
            assertTrue(gate.dispatch(key, isDown = false, repeatCount = 0, splashActive = false) { forwarded++; false })
            assertEquals("OK ($key) koji je preskočio splash ne stiže do prvog ekrana", 0, forwarded)
            assertEquals("ponavljanje ne preskače ponovo", 1, skips)
            // Sledeći, nov pritisak posle splasha ide normalno.
            assertTrue(gate.dispatch(key, isDown = true, repeatCount = 0, splashActive = false) { forwarded++; true })
            assertTrue(gate.dispatch(key, isDown = false, repeatCount = 0, splashActive = false) { forwarded++; true })
            assertEquals(2, forwarded)
        }
    }

    @Test
    fun story46_dpadSwallowedButDoesNotSkip() {
        for (key in dpad) {
            var skips = 0
            var forwarded = 0
            val gate = SplashKeyGate(onSkip = { skips++ })
            assertTrue(gate.dispatch(key, isDown = true, repeatCount = 0, splashActive = true) { forwarded++; false })
            assertTrue(gate.dispatch(key, isDown = false, repeatCount = 0, splashActive = true) { forwarded++; false })
            assertEquals("D-pad ($key) ne preskače", 0, skips)
            assertEquals("D-pad ($key) ne stiže do super tokom splasha", 0, forwarded)
        }
    }

    @Test
    fun story46_missedKeyUpDoesNotEatNextPress() {
        var forwarded = 0
        val gate = SplashKeyGate(onSkip = {})
        gate.dispatch(KeyEvent.KEYCODE_DPAD_CENTER, isDown = true, repeatCount = 0, splashActive = true) { forwarded++; true }
        // Otpuštanje je propušteno; nov pritisak posle splasha ide do prvog ekrana.
        assertTrue(gate.dispatch(KeyEvent.KEYCODE_DPAD_CENTER, isDown = true, repeatCount = 0, splashActive = false) { forwarded++; true })
        assertEquals(1, forwarded)
    }

    @Test
    fun story46_backAndOtherKeysForwardedExactlyOnce() {
        val cases = (ok + dpad).map { it to false } +
            listOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_VOLUME_UP).flatMap { listOf(it to true, it to false) }
        for ((key, splash) in cases) {
            var skips = 0
            var forwarded = 0
            val gate = SplashKeyGate(onSkip = { skips++ })
            val handled = gate.dispatch(key, isDown = true, repeatCount = 0, splashActive = splash) { forwarded++; true }
            assertEquals("taster $key (splash=$splash) ide do super tačno jednom", 1, forwarded)
            assertTrue("rezultat super se vraća", handled)
            assertEquals("Back i ostali ne preskaču", 0, skips)
        }
        val gate = SplashKeyGate(onSkip = {})
        assertFalse("false iz super se vraća nepromenjen", gate.dispatch(KeyEvent.KEYCODE_BACK, isDown = true, repeatCount = 0, splashActive = true) { false })
    }
}
