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
    focusTarget: FocusTarget<K>? = null,
    onArrow: (K, Direction) -> Boolean = { _, _ -> false },
    /** Ekran može da preusmeri strelicu na drugi element mreže (npr. gore iz prvog reda rezultata -> polje upita). */
    redirect: (K, Direction) -> K? = { _, _ -> null },
    content: @Composable BoxScope.(requesterFor: (K) -> FocusRequester, focused: (K) -> Unit) -> Unit,
) {
    val requesters = remember { mutableMapOf<K, FocusRequester>() }
    val requesterFor: (K) -> FocusRequester = { key -> requesters.getOrPut(key) { FocusRequester() } }
    var current by remember { mutableStateOf<K?>(null) }
    val splashActive = !LocalFocusEnabled.current

    LaunchedEffect(splashActive) {
        InitialFocus.target(splashActive, remembered, grid)?.let { requesterFor(it).tryFocus() }
    }

    // Prototip: ekran može da pomeri fokus kad stigne novo stanje (npr. rezultati posle Search, EXPERIENCE.md E1).
    // Ključ je ceo FocusTarget, pa isti element može da se traži ponovo novim [FocusTarget.seq]. Ne pre kraja splasha.
    LaunchedEffect(focusTarget, splashActive) {
        val target = focusTarget?.key ?: return@LaunchedEffect
        if (!splashActive && target in grid) requesterFor(target).tryFocus()
    }

    Box(
        modifier = modifier.onPreviewKeyEvent { event ->
            val direction = Direction.fromKeyCode(event.nativeKeyEvent.keyCode) ?: return@onPreviewKeyEvent false
            val from = current ?: return@onPreviewKeyEvent true
            if (event.type == KeyEventType.KeyDown) {
                if (onArrow(from, direction)) return@onPreviewKeyEvent true
                // Mreža se menja sa stanjem ekrana; element koji je nestao vraća fokus na početni.
                val to = redirect(from, direction)?.takeIf { it in grid }
                    ?: if (from in grid) grid.move(from, direction) else grid.first
                if (to != from) requesterFor(to).tryFocus()
            }
            true
        },
    ) {
        content(requesterFor) { key -> current = key }
    }
}

/**
 * N7 (pregled 5.1): u LazyRow kartica van ekrana nije komponovana, pa njen FocusRequester nije vezan; zahtev tada
 * ne sme da obori aplikaciju, fokus samo ostaje gde je.
 */
internal fun FocusRequester.tryFocus() {
    guardFocus { requestFocus() }
}

/**
 * N9: hvata samo IllegalStateException (nevezan FocusRequester u starijim verzijama Compose-a i pri brzom pomeranju
 * reda); svaka druga greška fokusa ostaje vidljiva. Pod JVM testom (FocusHostTryFocusTest).
 */
internal inline fun guardFocus(request: () -> Unit) {
    try {
        request()
    } catch (_: IllegalStateException) {
        // Fokus ostaje gde je.
    }
}

/** Zahtev ekrana da fokus pređe na [key]; [seq] razlikuje dva zahteva za isti element. */
data class FocusTarget<K>(val key: K, val seq: Long = 0)
