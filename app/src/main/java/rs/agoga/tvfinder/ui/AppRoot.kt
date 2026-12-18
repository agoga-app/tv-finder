package rs.agoga.tvfinder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.tv.material3.Surface
import rs.agoga.tvfinder.ui.components.LocalFocusEnabled
import rs.agoga.tvfinder.ui.keys.KeysScreen
import rs.agoga.tvfinder.ui.keys.KeysViewModel
import rs.agoga.tvfinder.ui.search.SearchScreen
import rs.agoga.tvfinder.ui.search.SearchViewModel
import rs.agoga.tvfinder.ui.search.countryName
import rs.agoga.tvfinder.ui.searchinapp.SearchInAppScreen
import rs.agoga.tvfinder.ui.searchinapp.SearchInAppViewModel
import rs.agoga.tvfinder.ui.settings.SettingsScreen
import rs.agoga.tvfinder.ui.settings.SettingsViewModel
import rs.agoga.tvfinder.ui.title.TitleScreen
import rs.agoga.tvfinder.ui.title.TitleViewModel
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppMotion

/**
 * Koren UI-ja (AD-11): crta ekran sa vrha steka iz [AppViewModel]. Dok [splashActive] traje,
 * nijedan element ne može da dobije fokus; početni fokus se daje tek kad splash nestane.
 * Back skida jedan ekran samo kad na steku ima šta da se skine; na korenu Back ide sistemu (UX-DR4).
 * Svaki ekran na steku ima svoj ViewModelStore; kad se ekran skine, store se čisti (ViewModel živi dok je ekran na steku).
 */
@Composable
fun AppRoot(viewModel: AppViewModel, splashActive: Boolean) {
    val stack by viewModel.stack.collectAsState()
    val entry = stack.last()
    val stores = remember { mutableMapOf<Long, ViewModelStore>() }
    val liveIds = stack.map { it.id }.toSet()
    (stores.keys - liveIds).forEach { stores.remove(it)?.clear() }
    DisposableEffect(Unit) { onDispose { stores.values.forEach { it.clear() } } }

    // Jedini BackHandler (UX-DR4). Na korenu ga E1 uključuje samo dok želi Back za sebe (#200: fokus nazad u polje upita).
    var rootBack by remember { mutableStateOf<(() -> Unit)?>(null) }
    BackHandler(enabled = stack.size > 1 || rootBack != null) { if (stack.size > 1) viewModel.back() else rootBack?.invoke() }

    val deps = LocalUiDeps.current
    fun <VM : ViewModel> vm(cls: Class<VM>, create: () -> VM): VM {
        val store = stores.getOrPut(entry.id) { ViewModelStore() }
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
        }
        return ViewModelProvider(store, factory)[cls]
    }

    CompositionLocalProvider(LocalFocusEnabled provides !splashActive) {
        Surface(modifier = Modifier.fillMaxSize()) {
            // Ključ je dubina steka: ekran koji se vrati Back-om nastaje iznova i fokusira zapamćen element.
            key(stack.size) {
                // Zapamćen fokus se čita jednom, kad ekran nastane: pamćenje fokusa menja stek, ali ne sme da
                // rekomponuje ceo ekran pri svakom pomeranju fokusa (v2, performanse na TV-u).
                val screenFocus = remember { entry.focusKey }
                // Prelaz ekrana v2 (DESIGN.md motion): fade 220 ms + pomak 16 dp odozdo.
                ScreenEnter {
                when (val screen = entry.screen) {
                    Screen.Search -> {
                    val searchVm = vm(SearchViewModel::class.java) {
                        SearchViewModel(
                            deps.queryRouter::run, deps.keyStore, deps.queryRouter::live,
                            installedApps = deps.installedApps.installed, region = deps.region.region,
                            phoneInput = deps.phoneInput,
                            findSimilar = deps.findSimilar,
                        )
                    }
                    // Priča 2.8: zahtev sa E2 „Find something similar“ pokreće isti tok kao na E1.
                    val similarRequest by viewModel.similarRequest.collectAsState()
                    LaunchedEffect(similarRequest) {
                        similarRequest?.let { card ->
                            viewModel.similarConsumed()
                            searchVm.similarTo(card)
                        }
                    }
                    SearchScreen(
                        viewModel = searchVm,
                        rememberedFocus = screenFocus,
                        onFocusChanged = viewModel::rememberFocus,
                        onOpenTitle = { card, from -> viewModel.navigate(Screen.Title(card), fromFocus = from) },
                        onOpenSettings = { from -> viewModel.navigate(Screen.Settings, fromFocus = from) },
                        onOpenKeys = { from -> viewModel.navigate(Screen.Keys, fromFocus = from) },
                        onRootBack = { rootBack = it },
                    )
                    }
                    is Screen.Title -> TitleScreen(
                        viewModel = vm(TitleViewModel::class.java) {
                            TitleViewModel(screen.card, deps.tmdb, deps.installedApps, deps.launchPlanner, deps.launcher)
                        },
                        rememberedFocus = screenFocus,
                        onFocusChanged = viewModel::rememberFocus,
                        onBack = { viewModel.back() },
                        country = countryName(deps.region.region),
                        onOpenSearchInApp = { service, title, original, yearType, from ->
                            viewModel.navigate(Screen.SearchInApp(service, title, original, yearType), fromFocus = from)
                        },
                        onFindSimilar = if (deps.findSimilar != null) ({ card -> viewModel.findSimilar(card) }) else null,
                    )
                    is Screen.SearchInApp -> SearchInAppScreen(
                        viewModel = vm(SearchInAppViewModel::class.java) {
                            SearchInAppViewModel(screen.service, screen.title, deps.launcher, deps.installedApps)
                        },
                        service = screen.service,
                        title = screen.title,
                        originalTitle = screen.originalTitle,
                        yearAndType = screen.yearAndType,
                        rememberedFocus = screenFocus,
                        onFocusChanged = viewModel::rememberFocus,
                        onBack = { viewModel.back() },
                    )
                    Screen.Settings -> SettingsScreen(
                        viewModel = vm(SettingsViewModel::class.java) {
                            SettingsViewModel(
                                deps.settings, deps.spendGuard.status, deps.spendGuard::refresh,
                                installedApps = deps.installedApps, regionPort = deps.region, selfCheck = deps.selfCheck,
                            )
                        },
                        region = deps.region.region,
                        rememberedFocus = screenFocus,
                        onFocusChanged = viewModel::rememberFocus,
                        onOpenKeys = { from -> viewModel.navigate(Screen.Keys, fromFocus = from) },
                    )
                    Screen.Keys -> KeysScreen(
                        viewModel = vm(KeysViewModel::class.java) { KeysViewModel(deps.keyStore, checkTmdb = deps.checkTmdbKey, checkClaude = deps.checkClaudeKey) },
                        rememberedFocus = screenFocus,
                        onFocusChanged = viewModel::rememberFocus,
                    )
                }
                }
            }
        }
    }
}

/** Ulaz ekrana: providnost i pomak se animiraju samo u fazi crtanja (graphicsLayer), bez rekompozicije sadržaja. */
@Composable
private fun ScreenEnter(content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, AppMotion.screen()) }
    Box(
        modifier = Modifier.fillMaxSize().graphicsLayer {
            alpha = progress.value
            translationY = AppDimens.screenOffset.toPx() * (1f - progress.value)
        },
    ) {
        content()
    }
}
