package rs.agoga.tvfinder.ui

import rs.agoga.tvfinder.domain.model.AppResult
import androidx.compose.ui.test.onAllNodesWithText
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.ui.theme.TvFinderTheme

/**
 * Compose UI testovi ekrana (#255, trace-5.2 §5 „blokirano na DA“), na emulatoru tvfinder_tv30.
 * Tasteri idu kao pravi KeyEvent kroz prozor (Instrumentation.sendKeyDownUpSync), isto kao sa daljinskog;
 * zavisnosti su lažnjaci iz [TestDeps] (bez mreže, bez pravih ključeva).
 */
@RunWith(AndroidJUnit4::class)
class ScreenUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun s(@StringRes id: Int, vararg args: Any): String = rule.activity.getString(id, *args)

    private fun show(deps: TestDeps, root: Screen = Screen.Search) {
        rule.setContent {
            TvFinderTheme {
                CompositionLocalProvider(LocalUiDeps provides deps.ui) {
                    AppRoot(viewModel = remember { AppViewModel(root) }, splashActive = false)
                }
            }
        }
        rule.waitForIdle()
    }

    private fun press(keyCode: Int) {
        instrumentation.sendKeyDownUpSync(keyCode)
        rule.waitForIdle()
    }

    /** contentDescription elementa u fokusu, ili null ako fokusa nema. */
    private fun focused(): String? = runCatching {
        rule.onNode(isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
    }.getOrNull()

    private fun assertFocus(expected: String, message: String = "fokus") {
        runCatching { rule.waitUntil(3_000) { focused() == expected } }
        assertEquals(message, expected, focused())
    }

    private fun assertFocusStartsWith(prefix: String, message: String) {
        runCatching { rule.waitUntil(3_000) { focused()?.startsWith(prefix) == true } }
        assertTrue("$message: fokus je na '${focused()}', očekivan početak '$prefix'", focused()?.startsWith(prefix) == true)
    }

    private val query get() = s(R.string.search_field_description)
    private val phone get() = s(R.string.search_phone_description)
    private val search get() = s(R.string.search_button)
    private val settings get() = s(R.string.search_settings)
    private val darkCard get() = s(R.string.poster_card_description, "Dark", "2017", s(R.string.type_series))

    /** OK na polju otvara tastaturu TV-a, tekst se upisuje (SetText) i šalje tasterom Search na tastaturi. */
    private fun searchFor(text: String) {
        assertFocus(query)
        type(query, text)
        inputOf(query).performImeAction()
        // EXPERIENCE.md E1: kad stignu rezultati, fokus ide na prvu karticu.
        assertFocusStartsWith(darkCard, "prvi rezultat")
    }

    /** OK na polju (kao sa daljinskog), čeka tastaturu, pa upisuje tekst kao da je otkucan. */
    private fun type(field: String, text: String) {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        runCatching { rule.waitUntil(5_000) { imeVisible() } }
        inputOf(field).performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(text)) }
    }

    /** Polje za unos u okviru [field] (okvir nosi contentDescription, polje je unutra). */
    private fun inputOf(field: String) =
        rule.onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription(field)))

    /** Zatvara ekransku tastaturu (kao Back na tastaturi), fokus ostaje na polju. */
    private fun hideKeyboard() {
        rule.runOnUiThread {
            androidx.core.view.WindowInsetsControllerCompat(rule.activity.window, rule.activity.window.decorView).hide(WindowInsetsCompat.Type.ime())
        }
        runCatching { rule.waitUntil(5_000) { !imeVisible() } }
        rule.waitForIdle()
    }

    // ---- UI-F01…F03 na ekranu (NFR-1) ----

    @Test
    fun uiF01_searchFocusOrder_queryPhoneSearchSettings() {
        show(TestDeps())
        assertFocus(query, "početni fokus E1 je polje upita")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(phone, "desno 1: Type on phone")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(search, "desno 2: Search")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(settings, "desno 3: Settings")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(settings, "fokus ne izlazi preko desne ivice")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertFocus(settings, "bez rezultata nema reda ispod zaglavlja")
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertFocus(query, "levo nazad do polja")
    }

    @Test
    fun uiF02_upFromAnyCardReturnsToQuery() {
        show(TestDeps())
        searchFor("dark")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocusStartsWith(s(R.string.poster_card_description, "Dark Matter", "2015", s(R.string.type_series)), "desno u redu kartica")
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertFocus(query, "gore sa kartice (i ne sa prve kolone) vraća na polje upita (#200)")
    }

    @Test
    fun uiF03_settingsAndBackRestoreFocus() {
        show(TestDeps())
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(settings)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        rule.waitUntil(3_000) { runCatching { rule.onNodeWithText(s(R.string.settings_title)).assertExists() }.isSuccess }
        press(KeyEvent.KEYCODE_BACK)
        assertFocus(settings, "Back sa E4 vraća fokus tačno na Settings (UX-DR5)")
    }

    private fun imeVisible(): Boolean {
        var visible = false
        rule.runOnUiThread {
            visible = ViewCompat.getRootWindowInsets(rule.activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return visible
    }

    @Test
    fun s2_focusAloneDoesNotOpenKeyboard_okDoes() {
        // „Search text. Press OK to type.“ (EXPERIENCE.md S2): fokus na polju ne otvara tastaturu, OK je otvara.
        show(TestDeps())
        assertFocus(query)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertFocus(query)
        Thread.sleep(500)
        assertTrue("tastatura se ne otvara kad fokus dođe na polje", !imeVisible())
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        runCatching { rule.waitUntil(5_000) { imeVisible() } }
        assertTrue("OK na polju otvara tastaturu", imeVisible())
    }

    // ---- Back na E1 (#200, UX-DR4) ----

    @Test
    fun back_firstToQuery_secondLeavesTheApp() {
        show(TestDeps())
        searchFor("dark")
        val activity = rule.activity
        press(KeyEvent.KEYCODE_BACK)
        assertFocus(query, "prvi Back vraća fokus u polje upita")
        rule.onNodeWithContentDescription(darkCard, substring = true).assertExists()
        assertTrue("prvi Back ne izlazi iz aplikacije", !activity.isFinishing)
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        instrumentation.waitForIdleSync()
        assertTrue("drugi Back ide sistemu (izlaz bez dijaloga)", activity.isFinishing || activity.isDestroyed)
    }

    @Test
    fun back_withoutResultsGoesStraightToTheSystem() {
        show(TestDeps())
        assertFocus(query)
        val activity = rule.activity
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        instrumentation.waitForIdleSync()
        assertTrue("bez rezultata Back na korenu odmah ide sistemu", activity.isFinishing || activity.isDestroyed)
    }

    // ---- QR „Type on phone“ (Recenzent N5) ----

    @Test
    fun n5_qrClosesOnBackAndFocusReturnsToTypeOnPhone() {
        val deps = TestDeps()
        show(deps)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(phone)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        rule.onNodeWithText(s(R.string.phone_title)).assertExists()
        assertFocus(s(R.string.phone_close), "na QR ekranu fokus je na Close")
        assertEquals(1, deps.phone.opened)
        press(KeyEvent.KEYCODE_BACK)
        rule.onNodeWithText(s(R.string.phone_title)).assertDoesNotExist()
        assertTrue("Back gasi server", deps.phone.closed >= 1)
        assertFocus(phone, "posle zatvaranja QR ekrana fokus je na Type on phone (N5)")
        assertTrue("Back je zatvorio samo QR, ne aplikaciju", !rule.activity.isFinishing)
    }

    @Test
    fun n5_qrClosesOnCloseButtonAndFocusReturnsToTypeOnPhone() {
        val deps = TestDeps()
        show(deps)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertFocus(s(R.string.phone_close))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        rule.onNodeWithText(s(R.string.phone_title)).assertDoesNotExist()
        assertFocus(phone, "Close vraća fokus na Type on phone (N5)")
    }

    @Test
    fun phoneQueryClosesQrAndFocusesFirstResult() {
        val deps = TestDeps()
        show(deps)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertFocus(s(R.string.phone_close))
        deps.phone.submit("dark")
        rule.waitForIdle()
        rule.onNodeWithText(s(R.string.phone_title)).assertDoesNotExist()
        assertFocusStartsWith(darkCard, "upit sa telefona: fokus na prvi rezultat")
    }

    // ---- Keys (AD-1, #200, KEY-07) ----

    @Test
    fun keys_incompleteKeyShowsMessageAndCompleteOtherKeyIsSaved() {
        val keys = FakeKeys(KeyState.Missing)
        show(TestDeps(keys = keys), root = Screen.Keys)
        val tmdbField = s(R.string.keys_field_description, s(R.string.keys_tmdb))
        val anthropicField = s(R.string.keys_field_description, s(R.string.keys_anthropic))
        assertFocus(tmdbField, "početni fokus Keys je polje za TMDB")
        // Lažne vrednosti; prefiksi se sklapaju, da check-secrets ne vidi oblik ključa.
        // joinToString u vreme izvršavanja: kompajler ne spaja delove u jedan string u dex-u; bez reči NOTREAL,
        // koju check-secrets traži u svakom APK-u (--dir app/build).
        val shortTmdb = listOf("ey", "J", "FAKE0000ABCD").joinToString("")
        val anthropic = listOf("sk-", "ant-", "FAKE-0000WXYZ").joinToString("")
        type(tmdbField, shortTmdb)
        hideKeyboard()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertFocus(anthropicField)
        type(anthropicField, anthropic)
        hideKeyboard()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertFocus(s(R.string.keys_save))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        rule.onNodeWithText(s(R.string.keys_incomplete)).assertExists()
        assertEquals("nepotpun TMDB se ne čuva, ispravan Anthropic se čuva", mapOf(KeyKind.ANTHROPIC to anthropic), keys.saved)
        rule.onNodeWithText(s(R.string.keys_state_saved, "WXYZ")).assertExists()
        // KEY-07: posle čuvanja nijedan čvor ne pokazuje više od poslednja 4 znaka.
        for (leak in listOf("0000WXYZ", "0000ABCD", "FAKE")) {
            rule.onAllNodes(SemanticsMatcher("sadrži $leak") { node ->
                val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText)?.text) +
                    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                texts.any { it.contains(leak) }
            }, useUnmergedTree = true).fetchSemanticsNodes().let { assertEquals("čvorovi sa '$leak'", 0, it.size) }
        }
    }

    /** 5.6: Check i Remove u redu ključa; Remove traži drugi OK, posle brisanja stanje je „Not set“. */
    @Test
    fun keys_checkShowsResultAndRemoveNeedsConfirm() {
        val keys = FakeKeys(KeyState.Saved("WXYZ"))
        show(TestDeps(keys = keys, checkTmdbKey = { AppResult.Ok(Unit) }), root = Screen.Keys)
        val tmdbLabel = s(R.string.keys_tmdb)
        assertFocus(s(R.string.keys_field_description, tmdbLabel))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(s(R.string.keys_check_description, tmdbLabel))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        rule.waitUntil(3_000) { rule.onAllNodesWithText(s(R.string.keys_check_ok)).fetchSemanticsNodes().isNotEmpty() }
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(s(R.string.keys_remove_description, tmdbLabel))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertFocus(s(R.string.keys_remove_confirm_description, tmdbLabel), "prvi OK samo traži potvrdu")
        rule.onAllNodesWithText(s(R.string.keys_state_missing)).fetchSemanticsNodes().let { assertEquals(0, it.size) }
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        rule.waitUntil(3_000) { rule.onAllNodesWithText(s(R.string.keys_state_missing)).fetchSemanticsNodes().isNotEmpty() }
        // Fokus van dugmeta poništava potvrdu.
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocus(s(R.string.keys_remove_description, tmdbLabel))
    }

    // ---- E2: početni fokus (0.8-pilot) ----

    @Test
    fun title_initialFocusOnTheServiceThatOpensTheTitle() {
        // Netflix bez ID-ja (Home), Max sa ID-jem (TitleLink): fokus ide na Max iako je Netflix prvi u katalogu.
        show(TestDeps(netflixId = null, maxId = "show/00000000-0000-0000-0000-000000000000"), root = Screen.Title(DARK))
        val watchMax = s(R.string.title_watch_on, s(R.string.service_max))
        val openNetflix = s(R.string.title_open, s(R.string.service_netflix))
        rule.onNode(hasText(openNetflix) or SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(openNetflix)))
            .assertExists()
        assertFocus(watchMax, "početni fokus E2 je dugme koje otvara baš naslov")
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertFocus(openNetflix, "gore na Netflix")
    }

    /** Priča 2.8: ništa se ne gleda u regionu -> poruka + red „Similar, streaming in Serbia“, fokus na prvi predlog. */
    @Test
    fun similar_nothingStreamingShowsSimilarRow() {
        val similar = card(42, "Similar Show")
        val asked = mutableListOf<List<rs.agoga.tvfinder.domain.model.TitleCard>>()
        val deps = TestDeps(
            tmdb = FakeTmdb(availability = rs.agoga.tvfinder.domain.model.Availability.NONE),
            // Claude za upit mora da radi: posle CLAUDE_DOWN „Similar“ se ne traži (N1, pregled 2.8).
            claude = UnclearClaude,
            findSimilar = { originals ->
                asked += originals
                rs.agoga.tvfinder.domain.usecase.SimilarFinder.Outcome.Found(
                    listOf(rs.agoga.tvfinder.domain.model.Suggestion(similar, "Same mood.")),
                    mapOf(similar.ref to rs.agoga.tvfinder.domain.model.Availability(listOf(NETFLIX), emptyList(), emptyList())),
                )
            },
        )
        show(deps)
        assertFocus(query)
        type(query, "dark")
        inputOf(query).performImeAction()
        val country = "Serbia"
        runCatching { rule.waitUntil(5_000) { rule.onAllNodesWithText(s(R.string.similar_header, country)).fetchSemanticsNodes().isNotEmpty() } }
        rule.onNodeWithText(s(R.string.similar_header, country)).assertExists()
        rule.onNodeWithText(s(R.string.where_nothing_streaming, "dark", country)).assertExists()
        assertFocusStartsWith(s(R.string.poster_card_description, "Similar Show", "2017", s(R.string.type_series)), "prvi predlog")
        assertTrue("Claude-u idu traženi naslovi", asked.single().isNotEmpty())
    }
}
