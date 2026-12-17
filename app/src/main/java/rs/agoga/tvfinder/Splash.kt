package rs.agoga.tvfinder

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Čista crna samo uz Agoga znak (BRAND.md), kao `splash_background` sistemskog splasha. */
private val SplashBlack = Color(0xFF000000)

/**
 * Priča 0.1b: prvi ekran se crta odmah ispod, a splash stoji preko njega SPLASH_VISIBLE_MS,
 * pa nestaje prelazom SPLASH_FADE_MS. [restored] je `savedInstanceState != null`.
 * [onSplashActive] javlja Activity-ju kad splash počne i kad nestane (gutanje D-pada i OK).
 */
@Composable
fun SplashHost(
    restored: Boolean,
    onSplashActive: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    // Odluka se donosi jednom; posle promene konfiguracije restored je true, pa splasha nema.
    val show = remember { SplashTiming.shouldShow(restored = restored) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(!show) }

    if (show) {
        LaunchedEffect(Unit) {
            // LaunchedEffect kreće posle primene prve kompozicije, pa prvi withFrameMillis čeka SLEDEĆI kadar:
            // vreme se meri od prvog kadra posle prvog iscrtavanja splasha (ne od onCreate). Splash je zato
            // vidljiv oko jedan kadar duže od SPLASH_VISIBLE_MS, na sigurnoj strani „najmanje“ iz spec (pregled N2).
            runSplash(
                nextFrameMs = { withFrameMillis { it } },
                setElapsed = { elapsedMs = it },
                setActive = { active ->
                    if (!active) finished = true
                    onSplashActive(active)
                },
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (!finished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = SplashTiming.alpha(elapsedMs) }
                    .background(SplashBlack),
                contentAlignment = Alignment.Center,
            ) {
                // Ista kutija 288 dp kao sistemski splash, pa je znak širok 150 dp i na istom mestu.
                // Ukras: TalkBack ime aplikacije već čita (BRAND.md, Pristupačnost).
                Image(
                    painter = painterResource(R.drawable.splash_icon),
                    contentDescription = null,
                    modifier = Modifier.size(288.dp),
                )
            }
        }
    }
}
