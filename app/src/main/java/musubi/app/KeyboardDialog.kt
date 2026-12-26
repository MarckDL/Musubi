@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package musubi.app

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import remote.Remotemessage.RemoteKeyCode

/**
 * Types on the TV with the phone's keyboard, letter by letter. [field] is what the TV holds,
 * or null when it announces no field (YouTube draws its own keyboard).
 */
@Composable
fun KeyboardDialog(
    field: String?,
    editText: (String) -> Unit,
    forgetTyped: () -> Unit,
    /** The text is searched on YouTube instead of typed: YouTube ignores typing. */
    youTube: Boolean,
    chooseYouTube: (Boolean) -> Unit,
    /** Null when the TV cannot be sent a search. */
    searchYouTube: ((String) -> Unit)?,
    sendKey: (RemoteKeyCode) -> Unit,
    close: () -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue()) }
    val searches = youTube && searchYouTube != null
    // Once the user types, this box leads: the TV's echo arrives late and would undo letters.
    var edited by remember { mutableStateOf(false) }
    LaunchedEffect(field) {
        if (!edited) value = field.orEmpty().let { TextFieldValue(it, TextRange(it.length)) }
    }
    val type = { new: TextFieldValue ->
        val changed = new.text != value.text
        value = new
        if (changed) {
            edited = true
            // Loose letters would only move YouTube around.
            if (!searches) editText(new.text)
        }
    }
    // The phone keyboard's own action key: there is no button for it.
    val done = {
        if (!searches) sendKey(RemoteKeyCode.KEYCODE_ENTER)
        else if (value.text.isNotBlank()) searchYouTube?.invoke(value.text)
        close()
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        forgetTyped()
        focus.requestFocus()
    }

    // At the top, so the phone's keyboard does not cover it.
    FloatingPanel("Escribir en la tele", close, Alignment.TopCenter) {
        if (searchYouTube != null) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(false to "Escribir", true to "YouTube").forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        searches == mode,
                        {
                            chooseYouTube(mode)
                            // Back to typing: the TV gets what the box already holds.
                            if (!mode && searches && value.text.isNotEmpty()) editText(value.text)
                        },
                        SegmentedButtonDefaults.itemShape(index, 2),
                    ) { Text(label) }
                }
            }
        }
        Text(
            if (searches) "Escribe y pulsa buscar en el teclado: se abre la búsqueda en YouTube."
            else "Lo que escribes aparece en la tele al momento. En apps con teclado propio llega sin tildes ni ñ.",
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value,
            type,
            Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = { Text("Texto") },
            trailingIcon = if (value.text.isEmpty()) null else {
                { IconButton({ type(TextFieldValue()) }) { Icon(Icons.Rounded.Close, "Borrar todo") } }
            },
            shape = MaterialTheme.shapes.large,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = if (searches) ImeAction.Search else ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { done() }, onSearch = { done() }),
        )
        // Without a button here, "Cerrar" was taken for the one that sends.
        if (searches) {
            Button({ done() }, Modifier.fillMaxWidth().height(52.dp), enabled = value.text.isNotBlank()) {
                Text("Buscar en YouTube")
            }
        }
        TextButton(close, Modifier.align(Alignment.End)) { Text("Cerrar") }
    }
}
