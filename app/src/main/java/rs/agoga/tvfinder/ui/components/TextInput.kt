package rs.agoga.tvfinder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.tv.material3.Text
import rs.agoga.tvfinder.ui.focus.tryFocus
import rs.agoga.tvfinder.ui.theme.AppColors
import rs.agoga.tvfinder.ui.theme.AppDimens
import rs.agoga.tvfinder.ui.theme.AppType

/**
 * Polje za tekst (prototip): sistemska ekranska tastatura TV-a otvara se sa OK na polju (EXPERIENCE.md S2).
 * Fokus kao FocusSurface: zlatni okvir; tokom splasha se ne fokusira. [secret] krije tekst (ključevi, AD-1).
 * [onSubmit] je taster Search/Done na tastaturi. v2 (#239): `query-bar` staklo 56 dp, potpuno zaobljeno, [leadingIcon] levo.
 */
@Composable
fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    contentDescription: String,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = AppType.headline,
    secret: Boolean = false,
    maxLength: Int = 300,
    leadingIcon: IconKind? = null,
) {
    // Okvir je fokusiran (sam okvir ili polje u njemu dok se kuca).
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    // „Press OK to type“ (EXPERIENCE.md S2): D-pad fokusira samo okvir, a polje za unos dobija fokus (i sesiju
    // ekranske tastature) tek posle OK. Inače tastatura TV-a iskoči čim fokus prođe kroz polje i zarobi D-pad
    // (nađeno UI testom na emulatoru tvfinder_tv30, #255). Strelica ili Search/Done vraćaju fokus na okvir.
    var editing by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    LaunchedEffect(editing) {
        if (editing) {
            field.tryFocus()
            keyboard?.show()
        }
    }
    val finish: () -> Unit = {
        onSubmit()
        if (editing) {
            editing = false
            keyboard?.hide()
            focusRequester.tryFocus()
        }
    }
    val focusEnabled = LocalFocusEnabled.current
    val shape = RoundedCornerShape(AppDimens.queryBarHeight / 2)
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(AppDimens.queryBarHeight)
            .onPreviewKeyEvent { event ->
                // OK (i Enter) na okviru otvara unos; pritisak se troši, da ne ide dalje.
                if (editing || event.nativeKeyEvent.keyCode !in OK_KEYS) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyUp) editing = true
                true
            }
            .focusRequester(focusRequester)
            .focusProperties { canFocus = focusEnabled }
            .onFocusChanged {
                focused = it.hasFocus
                if (!it.hasFocus) editing = false
                if (it.hasFocus) onFocused()
            }
            .focusable()
            .semantics { this.contentDescription = contentDescription }
            .background(if (focused) AppColors.surfaceFocus else AppColors.glass, shape)
            .border(
                if (focused) AppDimens.focusRingWidth else AppDimens.hairline,
                if (focused) AppColors.accent else AppColors.glassEdge,
                shape,
            ),
    ) {
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.take(maxLength)) },
            singleLine = true,
            textStyle = style.copy(color = AppColors.inkPrimary),
            cursorBrush = SolidColor(AppColors.accent),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                // #200: tastatura TV-a ne sme da pretvori prvo slovo ključa u veliko (eyJ -> EyJ).
                capitalization = KeyboardCapitalization.None,
                keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text,
                imeAction = if (secret) ImeAction.Done else ImeAction.Search,
                autoCorrectEnabled = !secret,
            ),
            keyboardActions = KeyboardActions(onSearch = { finish() }, onDone = { finish() }),
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(field)
                .focusProperties { canFocus = editing && focusEnabled },
            decorationBox = { inner ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppDimens.s3),
                    modifier = Modifier.padding(horizontal = AppDimens.s5),
                ) {
                    leadingIcon?.let { AppIcon(it, if (focused) AppColors.inkPrimary else AppColors.inkSecondary) }
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text(text = placeholder, style = style, color = AppColors.inkMuted, maxLines = 1)
                        inner()
                    }
                }
            },
        )
    }
}

/** DPAD_CENTER, ENTER, NUMPAD_ENTER (android.view.KeyEvent). */
private val OK_KEYS = setOf(android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)
