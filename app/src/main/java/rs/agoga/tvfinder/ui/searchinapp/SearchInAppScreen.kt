package rs.agoga.tvfinder.ui.searchinapp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.tv.material3.Text
import java.text.Normalizer
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.ui.components.NoticeBanner
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.SecondaryButton
import rs.agoga.tvfinder.ui.components.serviceName
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

private const val OPEN = "open"
private const val BACK = "back"
private val SearchInAppGrid = FocusGrid(listOf(listOf(OPEN, BACK)))

/** Verzija naziva za kucanje: bez dijakritika (Shōgun → Shogun), EXPERIENCE.md E3. */
fun typeable(title: String): String =
    Normalizer.normalize(title, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

@Composable
fun SearchInAppScreen(
    viewModel: SearchInAppViewModel,
    service: ServiceId,
    title: String,
    originalTitle: String?,
    yearAndType: String,
    rememberedFocus: String?,
    onFocusChanged: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val name = serviceName(service)
    val plain = typeable(title)
    FocusHost(
        grid = SearchInAppGrid,
        remembered = rememberedFocus,
        modifier = Modifier.fillMaxSize().background(AppColors.scrim),
    ) { requesterFor, focused ->
        val focus: (String) -> Unit = { key ->
            focused(key)
            onFocusChanged(key)
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                Text(text = stringResource(if (ServiceCatalog[service].searchUrlPrefix != null) R.string.search_in_app_lead_search else R.string.search_in_app_lead, name), style = AppType.title, color = AppColors.inkSecondary)
                Text(text = title.uppercase(), style = AppType.display, color = AppColors.inkPrimary, textAlign = TextAlign.Center)
                if (originalTitle != null && originalTitle != title) {
                    Text(text = originalTitle, style = AppType.body, color = AppColors.inkSecondary)
                }
                val typeLine = if (plain != title) stringResource(R.string.search_in_app_type, plain) + " · " + yearAndType else yearAndType
                Text(text = typeLine, style = AppType.body, color = AppColors.inkSecondary)
                if (state.serviceMissing) NoticeBanner(text = stringResource(R.string.title_service_missing, name))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                    val open = stringResource(R.string.title_open, name)
                    PrimaryButton(
                        text = open,
                        contentDescription = open,
                        focusRequester = requesterFor(OPEN),
                        onFocused = { focus(OPEN) },
                        onClick = viewModel::open,
                    )
                    SecondaryButton(
                        text = stringResource(R.string.back),
                        contentDescription = stringResource(R.string.back),
                        focusRequester = requesterFor(BACK),
                        onFocused = { focus(BACK) },
                        onClick = onBack,
                    )
                }
            }
        }
    }
}
