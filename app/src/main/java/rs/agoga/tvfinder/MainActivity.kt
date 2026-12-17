package rs.agoga.tvfinder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

/** Jedina Activity (AD-11). U 0.1 prikazuje jedan Compose for TV ekran sa tekstom „TV Finder“. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash (priča 0.1a) je početna tema iz manifesta; glavna tema se vraća pre super.onCreate,
        // pa splash nestaje čim se prvi ekran iscrta. Bez core-splashscreen biblioteke.
        setTheme(R.style.Theme_TvFinder)
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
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
