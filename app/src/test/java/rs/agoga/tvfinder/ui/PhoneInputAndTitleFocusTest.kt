package rs.agoga.tvfinder.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.domain.model.ClaudeStatus
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Query
import rs.agoga.tvfinder.domain.model.QueryState
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.PhoneInputEnd
import rs.agoga.tvfinder.domain.port.PhoneInputPort
import rs.agoga.tvfinder.domain.port.PhoneInputSession
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.ui.search.PhoneInputUi
import rs.agoga.tvfinder.ui.search.SearchFocus
import rs.agoga.tvfinder.ui.search.SearchPhase
import rs.agoga.tvfinder.ui.search.SearchUiState
import rs.agoga.tvfinder.ui.search.SearchViewModel
import rs.agoga.tvfinder.ui.search.isHeaderKey
import rs.agoga.tvfinder.ui.search.searchRows
import rs.agoga.tvfinder.ui.title.TitleFocus
import rs.agoga.tvfinder.ui.title.WatchButton
import rs.agoga.tvfinder.ui.title.WhereToWatch
import rs.agoga.tvfinder.ui.title.titleInitialFocus
import java.io.File

/** 0.8-pilot: „Type on phone“ u E1 (bez mikrofona) i početni fokus E2 na dugmetu koje otvara naslov. */
@OptIn(ExperimentalCoroutinesApi::class)
class PhoneInputAndTitleFocusTest {

    private val scope = TestScope()
    private val dark = TitleCard(TitleRef(MediaType.TV, 1), "Dark", "Dark", 2017, "o", null)

    @After fun tearDown() = scope.cancel()

    private object Keys : KeyStorePort {
        override fun state(kind: KeyKind): StateFlow<KeyState> = MutableStateFlow(KeyState.Saved("abcd"))
        override suspend fun read(kind: KeyKind): String? = null
        override suspend fun save(kind: KeyKind, value: String) = Unit
        override suspend fun remove(kind: KeyKind) = Unit
        override suspend fun markRejected(kind: KeyKind) = Unit
    }

    /** Lažni server: pamti povratne pozive, vreme teče po [scope]. */
    private inner class FakePhone(private val available: Boolean = true) : PhoneInputPort {
        var opened = 0
        var onQuery: ((String) -> Unit)? = null
        var onClosed: ((PhoneInputEnd) -> Unit)? = null
        val sessions = mutableListOf<FakeSession>()

        override fun open(onQuery: (String) -> Unit, onClosed: (PhoneInputEnd) -> Unit): PhoneInputSession? {
            opened++
            if (!available) return null
            this.onQuery = onQuery
            this.onClosed = onClosed
            return FakeSession(scope.testScheduler.currentTime + 120_000).also { sessions += it }
        }
    }

    private inner class FakeSession(private val expiresAt: Long) : PhoneInputSession {
        var closed = 0
        override val url = "http://192.168.1.23:50000/t/abc"
        override fun remainingMs(): Long = if (closed > 0) 0 else (expiresAt - scope.testScheduler.currentTime).coerceAtLeast(0)
        override fun close() {
            closed++
        }
    }

    private val submitted = mutableListOf<String>()

    private fun vm(phone: PhoneInputPort?) = SearchViewModel(
        runQuery = { q: Query ->
            submitted += q.text
            flowOf(QueryState(q.id, listOf(dark), emptyList(), ClaudeStatus.Done, tmdbDone = true))
        },
        keyStore = Keys,
        testScope = scope,
        phoneInput = phone,
    )

    @Test fun phoneButtonSitsNextToQueryAndThereIsNoMic() {
        val header = searchRows(SearchUiState()).first()
        assertEquals(listOf(SearchFocus.QUERY, SearchFocus.PHONE, SearchFocus.SEARCH, SearchFocus.SETTINGS), header)
        assertTrue(isHeaderKey(SearchFocus.PHONE))
        val strings = File("src/main/res/values/strings.xml").readText()
        assertTrue(strings.contains(">Type on phone<"))
        assertTrue(strings.contains(">Scan with your phone camera. Works on your home Wi-Fi.<"))
        for (gone in listOf("search_speak", "search_voice_soon", "Voice coming soon", "Say or type")) assertFalse(gone, strings.contains(gone))
        assertFalse("bez RECORD_AUDIO", File("src/main/AndroidManifest.xml").readText().contains("RECORD_AUDIO"))
    }

    @Test fun phoneQueryRunsSearchAndClosesOverlay() {
        val phone = FakePhone()
        val vm = vm(phone)
        scope.runCurrent()
        vm.openPhoneInput()
        assertEquals(PhoneInputUi.Showing("http://192.168.1.23:50000/t/abc", 120), vm.state.value.phone)

        phone.onQuery!!("nešto kao Dark")
        scope.runCurrent()
        assertNull("QR se zatvara", vm.state.value.phone)
        assertEquals(1, phone.sessions.single().closed)
        assertEquals("nešto kao Dark", vm.state.value.query)
        assertEquals(listOf("nešto kao Dark"), submitted)
        assertTrue(vm.state.value.phase is SearchPhase.Results)
        assertTrue("fokus ide na prvi rezultat", vm.state.value.focusFirstResult)
    }

    @Test fun countdownTicksAndClosesAt120s() {
        val phone = FakePhone()
        val vm = vm(phone)
        scope.runCurrent()
        vm.openPhoneInput()
        scope.advanceTimeBy(30_001)
        assertEquals(PhoneInputUi.Showing("http://192.168.1.23:50000/t/abc", 90), vm.state.value.phone)
        scope.advanceTimeBy(90_000)
        scope.runCurrent()
        assertNull(vm.state.value.phone)
        assertEquals(1, phone.sessions.single().closed)
        // Kasni upit stare sesije se odbacuje.
        phone.onQuery!!("kasno")
        scope.runCurrent()
        assertTrue(submitted.isEmpty())
    }

    @Test fun closeAndServerEndCloseTheOverlay() {
        val phone = FakePhone()
        val vm = vm(phone)
        scope.runCurrent()
        vm.openPhoneInput()
        vm.dismissPhoneInput()
        assertNull(vm.state.value.phone)
        assertEquals(1, phone.sessions[0].closed)

        vm.openPhoneInput()
        assertEquals("ponovno otvaranje pravi novu sesiju (novi token)", 2, phone.sessions.size)
        phone.onClosed!!(PhoneInputEnd.FAILED)
        scope.runCurrent()
        assertNull(vm.state.value.phone)
        scope.advanceTimeBy(200_000)
        assertTrue(submitted.isEmpty())
    }

    @Test fun noLanAddressShowsUnavailable() {
        val phone = FakePhone(available = false)
        val vm = vm(phone)
        vm.openPhoneInput()
        assertEquals(PhoneInputUi.Unavailable, vm.state.value.phone)
        vm.dismissPhoneInput()
        assertNull(vm.state.value.phone)
    }

    // ---- E2: početni fokus ----

    private fun link(s: ServiceId) = WatchButton(
        s, if (s == ServiceId.NETFLIX) LaunchPlanner.netflixTitleLink("80100172") else LaunchPlanner.maxTitleLink("show/abc"),
    )
    private fun home(s: ServiceId) = WatchButton(s, LaunchPlanner.homePlan(s, "Dark"))
    private fun buttons(vararg b: WatchButton) = WhereToWatch.Buttons(b.toList(), emptyList(), emptyList(), emptyList())

    @Test fun titleInitialFocusPrefersButtonThatOpensTheTitle() {
        assertEquals(TitleFocus.watch(ServiceId.MAX), titleInitialFocus(buttons(home(ServiceId.NETFLIX), link(ServiceId.MAX), home(ServiceId.DISNEY_PLUS))))
        assertEquals(TitleFocus.watch(ServiceId.NETFLIX), titleInitialFocus(buttons(link(ServiceId.MAX), link(ServiceId.NETFLIX))))
        assertEquals("bez TitleLink: redosled kataloga", TitleFocus.watch(ServiceId.NETFLIX), titleInitialFocus(buttons(home(ServiceId.NETFLIX), home(ServiceId.MAX))))
        assertEquals(TitleFocus.watch(ServiceId.DISNEY_PLUS), titleInitialFocus(buttons(home(ServiceId.DISNEY_PLUS))))
        assertEquals(
            "povratak sa E3 vraća zapamćeno dugme",
            TitleFocus.watch(ServiceId.NETFLIX),
            titleInitialFocus(buttons(home(ServiceId.NETFLIX), link(ServiceId.MAX)), remembered = TitleFocus.watch(ServiceId.NETFLIX)),
        )
        assertEquals(
            "„Back to results“ iz čekanja ne važi kad stignu dugmad",
            TitleFocus.watch(ServiceId.MAX),
            titleInitialFocus(buttons(home(ServiceId.NETFLIX), link(ServiceId.MAX)), remembered = TitleFocus.BACK),
        )
        assertNull(titleInitialFocus(WhereToWatch.Loading))
        assertNull(titleInitialFocus(WhereToWatch.Failed))
    }
}
