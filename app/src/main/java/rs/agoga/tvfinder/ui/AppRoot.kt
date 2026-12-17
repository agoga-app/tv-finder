package rs.agoga.tvfinder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.tv.material3.Surface
import rs.agoga.tvfinder.ui.components.LocalFocusEnabled
import rs.agoga.tvfinder.ui.showcase.ShowcaseDetailScreen
import rs.agoga.tvfinder.ui.showcase.ShowcaseScreen

/**
 * Koren UI-ja (AD-11): crta ekran sa vrha steka iz [AppViewModel]. Dok [splashActive] traje,
 * nijedan element ne može da dobije fokus; početni fokus se daje tek kad splash nestane.
 * Back skida jedan ekran samo kad na steku ima šta da se skine; na korenu Back ide sistemu (UX-DR4).
 */
@Composable
fun AppRoot(viewModel: AppViewModel, splashActive: Boolean) {
    val stack by viewModel.stack.collectAsState()
    val entry = stack.last()

    BackHandler(enabled = stack.size > 1) { viewModel.back() }

    CompositionLocalProvider(LocalFocusEnabled provides !splashActive) {
        Surface(modifier = Modifier.fillMaxSize()) {
            // Ključ je dubina steka: ekran koji se vrati Back-om nastaje iznova i fokusira zapamćen element.
            key(stack.size) {
                when (val screen = entry.screen) {
                    Screen.Showcase -> ShowcaseScreen(
                        rememberedFocus = entry.focusKey,
                        onFocusChanged = viewModel::rememberFocus,
                        onOpen = { from -> viewModel.navigate(Screen.ShowcaseDetail(from), fromFocus = from) },
                    )
                    is Screen.ShowcaseDetail -> ShowcaseDetailScreen(item = screen.item, onBack = { viewModel.back() })
                }
            }
        }
    }
}
