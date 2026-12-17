package rs.agoga.tvfinder.ui.search

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import rs.agoga.tvfinder.R
import rs.agoga.tvfinder.ui.components.PrimaryButton
import rs.agoga.tvfinder.ui.components.QrImage
import rs.agoga.tvfinder.ui.components.QrPicture
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.FocusHost
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType
import rs.agoga.tvfinder.util.qr.QrCode

/** Jedini fokusabilni element QR ekrana. Ne pamti se kao fokus E1: posle zatvaranja fokus se vraća na „Type on phone“. */
private const val CLOSE = "phone_close"
private val CloseGrid = FocusGrid(listOf(listOf(CLOSE)))

/** Jedan korak trake odbrojavanja traje sekund (linearno), kao tik odbrojavanja u SearchViewModel-u. */
private const val COUNTDOWN_STEP_MS = 1000

/**
 * „Type on phone“ (0.8-pilot, v2 #239): QR na beloj kartici 360 dp (zaobljenje 24 dp, tiha zona 4 modula ostaje) levo;
 * desno naslov u `display`, 3 numerisana koraka u `title`, adresa, tanka zlatna traka odbrojavanja 4 dp i
 * „Closes in 45 s“ u `caption`; Close (i Back, kroz E1) zatvara i gasi server. Bez LAN adrese: samo poruka i Close.
 */
@Composable
fun PhoneInputOverlay(phone: PhoneInputUi, onClose: () -> Unit) {
    FocusHost(
        grid = CloseGrid,
        remembered = CLOSE,
        modifier = Modifier.fillMaxSize().background(AppColors.bg).padding(horizontal = AppDimens.safeX, vertical = AppDimens.safeY),
    ) { requesterFor, focused ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(AppDimens.s7),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (phone is PhoneInputUi.Showing) {
                // N7: QR se pravi jednom po adresi i ne crta ponovo na svaki tik odbrojavanja (QrPicture je @Immutable).
                val picture = remember(phone.url) { QrPicture(QrCode.encodeText(phone.url)) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(AppDimens.qrCard).background(AppColors.qrLight, RoundedCornerShape(AppDimens.roundedXl)),
                ) {
                    QrImage(picture = picture, contentDescription = stringResource(R.string.phone_qr_description), modifier = Modifier.size(AppDimens.qrSize))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s4)) {
                Text(text = stringResource(R.string.phone_title), style = AppType.display, color = AppColors.inkPrimary)
                when (phone) {
                    is PhoneInputUi.Showing -> {
                        for (step in listOf(R.string.phone_step_1, R.string.phone_step_2, R.string.phone_step_3)) {
                            Text(text = stringResource(step), style = AppType.title, color = AppColors.inkPrimary)
                        }
                        Text(text = stringResource(R.string.phone_or_open), style = AppType.body, color = AppColors.inkSecondary)
                        Text(text = phone.url, style = AppType.body, color = AppColors.inkSecondary)
                        Countdown(phone)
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

/** Tanka zlatna traka koja se skraćuje (ukupno = prva viđena vrednost za ovu adresu) i „Closes in N s“. */
@Composable
private fun Countdown(phone: PhoneInputUi.Showing) {
    val total = remember(phone.url) { phone.secondsLeft.coerceAtLeast(1) }
    val fraction by animateFloatAsState(
        targetValue = (phone.secondsLeft.toFloat() / total).coerceIn(0f, 1f),
        animationSpec = tween(COUNTDOWN_STEP_MS, easing = LinearEasing),
        label = "countdown",
    )
    Column(verticalArrangement = Arrangement.spacedBy(AppDimens.s2), modifier = Modifier.padding(top = AppDimens.s2)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppDimens.countdownBar)
                .drawBehind {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(AppColors.glass, cornerRadius = r)
                    drawRoundRect(AppColors.accent, size = Size(size.width * fraction, size.height), cornerRadius = r)
                },
        )
        Text(text = stringResource(R.string.phone_closes_in, phone.secondsLeft), style = AppType.caption, color = AppColors.inkMuted)
    }
}
