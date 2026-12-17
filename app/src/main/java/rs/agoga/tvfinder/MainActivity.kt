package rs.agoga.tvfinder

import android.os.Bundle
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
    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash (priča 0.1a) je početna tema iz manifesta; glavna tema se vraća pre super.onCreate,
        // pa splash nestaje čim se prvi ekran iscrta. Bez core-splashscreen biblioteke.
        setTheme(R.style.Theme_TvFinder)
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = TemporaryDarkColors) {
                HomePlaceholder()
            }
        }
    }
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
