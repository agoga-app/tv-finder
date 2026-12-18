package rs.agoga.tvfinder.ui

import androidx.compose.runtime.staticCompositionLocalOf
import rs.agoga.tvfinder.di.AppContainer
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.LauncherPort
import rs.agoga.tvfinder.domain.port.PhoneInputPort
import rs.agoga.tvfinder.domain.port.RegionPort
import rs.agoga.tvfinder.domain.port.SelfCheckPort
import rs.agoga.tvfinder.domain.port.SettingsPort
import rs.agoga.tvfinder.domain.port.TmdbPort
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.domain.usecase.QueryRouter
import rs.agoga.tvfinder.domain.usecase.SimilarFinder
import rs.agoga.tvfinder.domain.usecase.SpendGuard
import rs.agoga.tvfinder.domain.model.TitleCard

/**
 * Sve što ViewModel-i ekrana traže od ostatka aplikacije (AD-11: composable ne zove portove, ViewModel zove).
 * MainActivity ga pravi iz AppContainer-a i daje kroz [LocalUiDeps]; AppRoot ga predaje fabrikama ViewModel-a.
 */
class UiDeps(
    val queryRouter: QueryRouter,
    val tmdb: TmdbPort,
    val installedApps: InstalledAppsPort,
    val launchPlanner: LaunchPlanner,
    val launcher: LauncherPort,
    val keyStore: KeyStorePort,
    val settings: SettingsPort,
    val spendGuard: SpendGuard,
    val region: RegionPort,
    val phoneInput: PhoneInputPort,
    /** 5.6: „Check“ za TMDB ključ; null u UI testovima bez provere. */
    val checkTmdbKey: (suspend () -> AppResult<Unit>)? = null,
    /** 5.6: „Check“ za Claude ključ, kroz GuardedClaude (SpendGuard). */
    val checkClaudeKey: (suspend () -> AppResult<Unit>)? = null,
    /** Samoprovera (priča 5.5); null = red „Run self-check“ se ne prikazuje (npr. lažne zavisnosti u testu). */
    val selfCheck: SelfCheckPort? = null,
    /** Priča 2.8 „Slično i dostupno“: SimilarFinder.find (Claude kroz SpendGuard); null = bez reda „Similar“ i dugmeta na E2. */
    val findSimilar: (suspend (List<TitleCard>) -> SimilarFinder.Outcome)? = null,
) {
    companion object {
        fun from(c: AppContainer) = UiDeps(
            c.queryRouter, c.tmdb, c.installedApps, c.launchPlanner, c.launcher, c.keys, c.settings, c.spendGuard, c.region, c.phoneInput,
            checkTmdbKey = c.checkTmdbKey,
            checkClaudeKey = c.checkClaudeKey,
            selfCheck = c.selfCheck,
            findSimilar = c.findSimilar,
        )
    }
}

val LocalUiDeps = staticCompositionLocalOf<UiDeps> { error("UiDeps nije postavljen (MainActivity)") }
