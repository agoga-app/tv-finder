package rs.agoga.tvfinder

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme

// Privremena tamna šema za ekran iz 0.1, da posle crnog splasha nema belog bleska (Murat #149 N1).
// Boje su iz DESIGN.md ({colors.bg}, {colors.ink-primary}); konačna tema dolazi u priči 0.3.
private val TemporaryDarkColors = darkColorScheme(
    background = Color(0xFF0E1116),
    surface = Color(0xFF0E1116),
    onBackground = Color(0xFFF2F4F7),
    onSurface = Color(0xFFF2F4F7),
)

/** Jedina Activity (AD-11). U 0.1 prikazuje jedan Compose for TV ekran sa tekstom „TV Finder“. */
class MainActivity : ComponentActivity() {

    /** Dok traje splash iz priče 0.1b (sa prelazom), D-pad i OK se ne prosleđuju prvom ekranu. */
    private var splashActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Sistemski splash (priča 0.1a, sloj 1) je početna tema iz manifesta; glavna tema se vraća
        // pre super.onCreate. Bez core-splashscreen biblioteke. Splash koji se na TV-u zaista vidi
        // je Compose splash iz priče 0.1b (SplashHost), samo kad nema sačuvanog stanja.
        setTheme(R.style.Theme_TvFinder)
        super.onCreate(savedInstanceState)
        val restored = savedInstanceState != null
        splashActive = !restored
        setContent {
            MaterialTheme(colorScheme = TemporaryDarkColors) {
                SplashHost(restored = restored, onSplashActive = { splashActive = it }) {
                    HomePlaceholder()
                }
            }
        }
    }

    // Back nije u skupu koji se guta, pa zatvara aplikaciju odmah, bez čekanja splasha.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        SplashTiming.swallowsKey(event.keyCode, splashActive) || super.dispatchKeyEvent(event)
}

@Composable
private fun HomePlaceholder() {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.displayMedium,
            )
        }
    }
}
