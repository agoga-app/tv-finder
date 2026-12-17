package rs.agoga.tvfinder.ui.focus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import rs.agoga.tvfinder.ui.components.LocalFocusEnabled

/**
 * Priča 0.3: veza između čiste logike fokusa ([FocusGrid], [InitialFocus]) i Compose-a.
 * - Početni fokus: tek kad splash završi ([LocalFocusEnabled] postane true), na zapamćen element
 *   ili na prvi element mreže.
 * - Strelice: svaka ide kroz [FocusGrid.move]; taster se uvek troši, pa fokus ne izlazi preko ivice
 *   ni iz ekrana, a redosled je baš onaj pod JVM testom.
 * [onFocusKey] dobija ključ svakog elementa koji dobije fokus (AppViewModel ga pamti za Back).
 */
@Composable
fun <K> FocusHost(
    grid: FocusGrid<K>,
    remembered: K?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(requesterFor: (K) -> FocusRequester, focused: (K) -> Unit) -> Unit,
) {
    val requesters = remember(grid) { mutableMapOf<K, FocusRequester>() }
    val requesterFor: (K) -> FocusRequester = { key -> requesters.getOrPut(key) { FocusRequester() } }
    var current by remember { mutableStateOf<K?>(null) }
    val splashActive = !LocalFocusEnabled.current

    LaunchedEffect(splashActive) {
        InitialFocus.target(splashActive, remembered, grid)?.let { requesterFor(it).requestFocus() }
    }

    Box(
        modifier = modifier.onPreviewKeyEvent { event ->
            val direction = Direction.fromKeyCode(event.nativeKeyEvent.keyCode) ?: return@onPreviewKeyEvent false
            val from = current ?: return@onPreviewKeyEvent true
            if (event.type == KeyEventType.KeyDown) {
                val to = grid.move(from, direction)
                if (to != from) requesterFor(to).requestFocus()
            }
            true
        },
    ) {
        content(requesterFor) { key -> current = key }
    }
}
