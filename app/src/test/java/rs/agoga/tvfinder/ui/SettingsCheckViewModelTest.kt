package rs.agoga.tvfinder.ui

import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.domain.FakeSettings
import rs.agoga.tvfinder.domain.model.CheckOutcome
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.RegionSource
import rs.agoga.tvfinder.domain.model.SelfCheckReport
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.model.SpendStatus
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.RegionPort
import rs.agoga.tvfinder.domain.port.SelfCheckPort
import rs.agoga.tvfinder.ui.settings.AppRow
import rs.agoga.tvfinder.ui.settings.SelfCheckUi
import rs.agoga.tvfinder.ui.settings.SettingsFocus
import rs.agoga.tvfinder.ui.settings.SettingsViewModel
import rs.agoga.tvfinder.ui.settings.settingsGrid
import rs.agoga.tvfinder.ui.focus.Direction

/** Priče 5.5, 5.6 i 5.7 na ekranu Settings: samoprovera, „Apps on this TV“, „Check again“, zastavica dijagnostike. */
class SettingsCheckViewModelTest {
    private val now = CoroutineScope(Dispatchers.Unconfined)
    private val spend = MutableStateFlow(SpendStatus(YearMonth.of(2026, 12), 0, 0, SpendLimit.DEFAULT, LocalDate.of(2027, 1, 1), unknownModelSeen = null))

    private class Installed(var now: Set<ServiceId>) : InstalledAppsPort {
        private val flow = MutableStateFlow(now)
        var refreshes = 0
        override val installed: StateFlow<Set<ServiceId>> = flow
        override fun refresh() { refreshes++; flow.value = now }
    }

    private class Region : RegionPort {
        var next = DetectedRegion("RS", RegionSource.TIME_ZONE)
        var refreshes = 0
        override val region: DetectedRegion get() = DetectedRegion("RS", RegionSource.TIME_ZONE)
        override fun refresh(): DetectedRegion { refreshes++; return next }
    }

    private class GatedCheck : SelfCheckPort {
        var gate = CompletableDeferred<SelfCheckReport>()
        var runs = 0
        override suspend fun run(): SelfCheckReport { runs++; return gate.await() }
    }

    private fun vm(
        installed: Installed = Installed(setOf(ServiceId.NETFLIX)),
        region: Region = Region(),
        check: SelfCheckPort? = GatedCheck(),
        diagAvailable: Boolean = false,
        diag: MutableList<Boolean> = mutableListOf(),
    ): SettingsViewModel {
        var on = false
        return SettingsViewModel(
            FakeSettings(), spend, testScope = now,
            installedApps = installed, regionPort = region, selfCheck = check,
            diagAvailable = diagAvailable, diagEnabled = { on }, setDiag = { on = it && diagAvailable; diag += it },
        )
    }

    @Test fun story56_appsOnThisTv_listsTheWholeCatalogInOrder() {
        val vm = vm(installed = Installed(setOf(ServiceId.MAX)))
        assertEquals(ServiceCatalog.all.map { AppRow(it.displayName, it.id == ServiceId.MAX) }, vm.state.value.apps)
    }

    @Test fun story56_checkAgain_rereadsInstalledAppsAndRegion() {
        val installed = Installed(emptySet())
        val region = Region()
        val vm = vm(installed = installed, region = region)
        assertTrue(vm.state.value.apps.none { it.installed })
        installed.now = setOf(ServiceId.NETFLIX)
        region.next = DetectedRegion("HR", RegionSource.LOCALE)
        vm.checkAgain()
        assertEquals(1, installed.refreshes)
        assertEquals(1, region.refreshes)
        assertEquals(listOf("Netflix"), vm.state.value.apps.filter { it.installed }.map { it.name })
        assertEquals("HR", vm.state.value.region?.code)
    }

    @Test fun story55_runSelfCheck_showsRunningThenResult_andIgnoresSecondPress() {
        val check = GatedCheck()
        val vm = vm(check = check)
        assertTrue(vm.state.value.selfCheckAvailable)
        assertEquals(SelfCheckUi.Idle, vm.state.value.selfCheck)
        vm.runSelfCheck()
        assertEquals(SelfCheckUi.Running, vm.state.value.selfCheck)
        vm.runSelfCheck()
        assertEquals("drugi pritisak dok traje ne pokreće novu proveru", 1, check.runs)
        val report = SelfCheckReport(CheckOutcome.Ok, CheckOutcome.Http(403), emptyList())
        check.gate.complete(report)
        assertEquals(SelfCheckUi.Done(report), vm.state.value.selfCheck)
    }

    @Test fun m2_selfCheckThatThrowsEndsAsUnexpected_neverStuckAndNoKeyInState() {
        val fakeKey = "NOTREAL_tmdb_" + "k".repeat(30)
        val vm = vm(check = object : SelfCheckPort {
            override suspend fun run(): SelfCheckReport = throw IllegalStateException(fakeKey)
        })
        vm.runSelfCheck()
        val done = vm.state.value.selfCheck
        assertTrue("nije zaglavljeno na Running: $done", done is SelfCheckUi.Done)
        done as SelfCheckUi.Done
        assertEquals(CheckOutcome.Unexpected, done.report.tmdb)
        assertEquals(CheckOutcome.Unexpected, done.report.wikidata)
        assertFalse("ključ nikad u stanju", vm.state.value.toString().contains(fakeKey.takeLast(10)))
    }

    @Test fun story55_withoutSelfCheckPortTheRowIsAbsent() {
        val vm = vm(check = null)
        assertFalse(vm.state.value.selfCheckAvailable)
        vm.runSelfCheck()
        assertEquals(SelfCheckUi.Idle, vm.state.value.selfCheck)
    }

    @Test fun story57_diagToggleOnlyWhenAvailable() {
        val calls = mutableListOf<Boolean>()
        val release = vm(diagAvailable = false, diag = calls)
        release.toggleDiag()
        assertFalse(release.state.value.diagAvailable)
        assertFalse(release.state.value.diagOn)
        assertTrue("release build ne dira zastavicu", calls.isEmpty())

        val debug = vm(diagAvailable = true, diag = calls)
        assertFalse("podrazumevano isključena", debug.state.value.diagOn)
        debug.toggleDiag()
        assertTrue(debug.state.value.diagOn)
        debug.toggleDiag()
        assertFalse(debug.state.value.diagOn)
        assertEquals(listOf(true, false), calls)
    }

    @Test fun settingsGrid_newRowsFollowKeysInScreenOrder() {
        val g = settingsGrid(selfCheck = true, checkAgain = true, diag = true)
        assertEquals(SettingsFocus.LIMIT, g.first)
        assertEquals(SettingsFocus.SELF_CHECK, g.move(SettingsFocus.KEYS, Direction.DOWN))
        assertEquals(SettingsFocus.CHECK_AGAIN, g.move(SettingsFocus.SELF_CHECK, Direction.DOWN))
        assertEquals(SettingsFocus.DIAG, g.move(SettingsFocus.CHECK_AGAIN, Direction.DOWN))
        assertEquals(SettingsFocus.DIAG, g.move(SettingsFocus.DIAG, Direction.DOWN))
        val release = settingsGrid(selfCheck = true, checkAgain = true, diag = false)
        assertFalse("release nema red dijagnostike", SettingsFocus.DIAG in release)
        assertEquals(SettingsFocus.CHECK_AGAIN, release.move(SettingsFocus.CHECK_AGAIN, Direction.DOWN))
    }
}
