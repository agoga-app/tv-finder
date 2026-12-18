package rs.agoga.tvfinder.ui

import android.view.KeyEvent
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.SPLASH_TOTAL_MS
import rs.agoga.tvfinder.SplashHost
import rs.agoga.tvfinder.SplashKeyGate
import rs.agoga.tvfinder.ui.theme.TvFinderTheme

/**
 * SP-01 (FR-18, priča 4.6) na emulatoru: OK tokom splasha ga preskače, D-pad se guta i ne preskače,
 * a početni fokus E1 dolazi tek posle splasha. Ožičenje je isto kao u MainActivity: [SplashKeyGate] na nivou
 * prozora (Window.Callback.dispatchKeyEvent), [SplashHost] oko [AppRoot]; zavisnosti su lažnjaci ([TestDeps]).
 * Sat kadrova je ručni (mainClock), pa „pre kraja splasha“ znači manje od [SPLASH_TOTAL_MS] virtuelnog vremena.
 */
@RunWith(AndroidJUnit4::class)
class SplashUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var splashActive by mutableStateOf(false)
    private var skipped by mutableStateOf(false)
    private var forwarded = mutableListOf<Int>()

    private fun focused(): String? = runCatching {
        rule.onNode(isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
    }.getOrNull()

    private fun press(keyCode: Int) {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(keyCode)
    }

    private fun start() {
        val gate = SplashKeyGate(onSkip = { skipped = true })
        rule.runOnUiThread {
            val window = rule.activity.window
            val original = window.callback
            // Isto kao MainActivity.dispatchKeyEvent: odluka je u SplashKeyGate, dalje ide samo taster koji se ne guta.
            window.callback = object : Window.Callback by original {
                override fun dispatchKeyEvent(event: KeyEvent): Boolean =
                    splashKeys(gate, event) { forwarded += event.keyCode; original.dispatchKeyEvent(event) }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            TvFinderTheme {
                SplashHost(restored = false, skipRequested = { skipped }, onSplashActive = { splashActive = it }) {
                    CompositionLocalProvider(LocalUiDeps provides remember { TestDeps() }.ui) {
                        AppRoot(viewModel = remember { AppViewModel() }, splashActive = splashActive)
                    }
                }
            }
        }
    }

    private fun splashKeys(gate: SplashKeyGate, event: KeyEvent, forward: () -> Boolean): Boolean =
        gate.dispatch(event.keyCode, event.action == KeyEvent.ACTION_DOWN, event.repeatCount, splashActive, forward)

    @Test
    fun sp01_okSkipsSplashAndFocusArrivesOnQuery() {
        start()
        rule.mainClock.advanceTimeBy(600)
        assertTrue("splash traje", splashActive)
        assertEquals("tokom splasha ništa nema fokus", null, focused())

        press(KeyEvent.KEYCODE_DPAD_DOWN)
        rule.mainClock.advanceTimeBy(200)
        assertTrue("D-pad se guta i ne preskače splash", splashActive)
        assertFalse(skipped)
        assertEquals("tokom splasha ništa nema fokus (ni posle D-pada)", null, focused())

        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("OK traži preskakanje", skipped)
        rule.mainClock.advanceTimeBy(200)
        rule.waitForIdle()
        assertFalse("OK preskače splash na sledećem kadru, posle ~1 s od ukupno $SPLASH_TOTAL_MS ms", splashActive)
        assertTrue("splash je kraći od punog trajanja", rule.mainClock.currentTime < SPLASH_TOTAL_MS)

        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertEquals(
            "posle splasha početni fokus je polje upita",
            rule.activity.getString(R.string.search_field_description),
            focused(),
        )
        assertTrue("ni DOWN ni OK iz splasha nisu prosleđeni ekranu", forwarded.none { it == KeyEvent.KEYCODE_DPAD_CENTER || it == KeyEvent.KEYCODE_DPAD_DOWN })
    }

    @Test
    fun sp01_withoutOkSplashRunsItsFullLength() {
        start()
        rule.mainClock.advanceTimeBy(SPLASH_TOTAL_MS - 500)
        assertTrue("bez OK splash i dalje traje pre ${SPLASH_TOTAL_MS} ms", splashActive)
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertFalse("splash se završava sam", splashActive)
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertEquals(rule.activity.getString(R.string.search_field_description), focused())
    }
}
