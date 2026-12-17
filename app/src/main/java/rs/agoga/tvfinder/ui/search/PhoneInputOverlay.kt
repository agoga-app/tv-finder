package rs.agoga.tvfinder.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.QrImage
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType
import rs.agoga.tvfinder.util.qr.QrCode

/** Jedini fokusabilni element QR ekrana. Ne pamti se kao fokus E1: posle zatvaranja fokus se vraća na „Type on phone“. */
private const val CLOSE = "phone_close"
private val CloseGrid = FocusGrid(listOf(listOf(CLOSE)))

/**
 * „Type on phone“ (0.8-pilot): QR + adresa + uputa + odbrojavanje; Close (i Back, kroz E1) zatvara i gasi server.
 * Bez LAN adrese: samo poruka i Close.
 */
@Composable
fun PhoneInputOverlay(phone: PhoneInputUi, onClose: () -> Unit) {
    FocusHost(
        grid = CloseGrid,
        remembered = CLOSE,
        modifier = Modifier.fillMaxSize().background(AppColors.bg).padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
    ) { requesterFor, focused ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(AppDimens.s6),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (phone is PhoneInputUi.Showing) {
                val code = remember(phone.url) { QrCode.encodeText(phone.url) }
                QrImage(code = code, contentDescription = stringResource(R.string.phone_qr_description), modifier = Modifier.size(AppDimens.qrSize))
            }
            Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                Text(text = stringResource(R.string.phone_title), style = AppType.display, color = AppColors.inkPrimary)
                when (phone) {
                    is PhoneInputUi.Showing -> {
                        Text(text = stringResource(R.string.phone_hint), style = AppType.title, color = AppColors.inkPrimary)
                        Text(text = stringResource(R.string.phone_or_open), style = AppType.body, color = AppColors.inkSecondary)
                        Text(text = phone.url, style = AppType.body, color = AppColors.inkSecondary)
                        Text(text = stringResource(R.string.phone_closes_in, phone.secondsLeft), style = AppType.body, color = AppColors.inkMuted)
                    }
                    PhoneInputUi.Unavailable ->
                        Text(text = stringResource(R.string.phone_unavailable), style = AppType.title, color = AppColors.inkSecondary)
                }
                PrimaryButton(
                    text = stringResource(R.string.phone_close),
                    contentDescription = stringResource(R.string.phone_close),
                    focusRequester = requesterFor(CLOSE),
                    onFocused = { focused(CLOSE) },
                    onClick = onClose,
                )
            }
        }
    }
}
