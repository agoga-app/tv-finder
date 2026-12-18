package rs.agoga.tvfinder.ui

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.domain.model.CheckOutcome
import rs.agoga.tvfinder.domain.model.SelfCheckReport
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceCheck
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.port.SelfCheckPort
import rs.agoga.tvfinder.ui.theme.TvFinderTheme

/**
 * Settings, priče 5.5 i 5.6 (Compose UI na emulatoru tvfinder_tv30, nikad na TV-u). Lažna samoprovera, bez mreže.
 * Redosled fokusa: limit, Haiku, Keys, Run self-check, Check again (Diagnostic log samo u debug buildu, posle njih).
 */
@RunWith(AndroidJUnit4::class)
class SettingsUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun s(@StringRes id: Int, vararg args: Any): String = rule.activity.getString(id, *args)

    private class FakeCheck : SelfCheckPort {
        val gate = CompletableDeferred<SelfCheckReport>()
        var runs = 0
        override suspend fun run(): SelfCheckReport { runs++; return gate.await() }
    }

    private fun show(deps: TestDeps) {
        rule.setContent {
            TvFinderTheme {
                CompositionLocalProvider(LocalUiDeps provides deps.ui) {
                    AppRoot(viewModel = remember { AppViewModel(Screen.Settings) }, splashActive = false)
                }
            }
        }
        rule.waitForIdle()
    }

    private fun press(keyCode: Int, times: Int = 1) {
        repeat(times) {
            instrumentation.sendKeyDownUpSync(keyCode)
            rule.waitForIdle()
        }
    }

    private fun focused(): String? = runCatching {
        rule.onNode(isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
    }.getOrNull()

    private fun assertFocus(expected: String, message: String) {
        runCatching { rule.waitUntil(3_000) { focused() == expected } }
        assertEquals(message, expected, focused())
    }

    @Test
    fun selfCheck55_runFromSettings_showsOkAndHttpCode_onlyOnce() {
        val check = FakeCheck()
        show(TestDeps(selfCheck = check))
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 3)
        assertFocus(s(R.string.settings_selfcheck_description), "dole 3: Run self-check")
        rule.onNodeWithText(s(R.string.settings_check_tmdb)).assertIsDisplayed()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("drugi OK dok provera traje ne pokreće novu", 1, check.runs)
        check.gate.complete(
            SelfCheckReport(
                CheckOutcome.Ok, CheckOutcome.Http(403),
                ServiceCatalog.all.map { ServiceCheck(it, it.id == ServiceId.NETFLIX) },
            ),
        )
        rule.waitForIdle()
        rule.onNodeWithText(s(R.string.settings_check_ok)).assertIsDisplayed()
        rule.onNodeWithText(s(R.string.settings_check_http, 403)).assertIsDisplayed()
        assertFocus(s(R.string.settings_selfcheck_description), "fokus ostaje na dugmetu")
    }

    @Test
    fun story56_appsOnThisTv_listsCatalog_andCheckAgainRereads() {
        val deps = TestDeps(selfCheck = FakeCheck())
        show(deps)
        // Svaka usluga iz kataloga ima red (Prime Video i Apple TV ulaze sami kad uđu u katalog).
        for (service in ServiceCatalog.all) {
            assertTrue("red za ${service.displayName}", rule.onAllNodesWithTextCount(service.displayName) >= 1)
        }
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 4)
        assertFocus(s(R.string.settings_check_again_description), "dole 4: Check again")
        rule.onNodeWithText(s(R.string.settings_check_again)).assertIsDisplayed()
        val before = deps.installed.refreshes
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("Check again ponovo čita instalirane usluge", before + 1, deps.installed.refreshes)
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextCount(text: String): Int =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size
}
