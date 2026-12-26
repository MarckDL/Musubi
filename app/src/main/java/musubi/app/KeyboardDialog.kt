package musubi.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.unit.dp
import remote.Remotemessage.RemoteKeyCode

/**
 * Edits the field focused on the TV with the phone's keyboard. [field] is what the TV holds,
 * or null when it announces no field (YouTube draws its own keyboard).
 */
@Composable
fun KeyboardDialog(
    field: String?,
    editText: (String) -> Unit,
    /** Null when the TV cannot be sent a search. */
    searchYouTube: ((String) -> Unit)?,
    sendKey: (RemoteKeyCode) -> Unit,
    close: () -> Unit,
) {
    // Starts over whenever the TV's content changes, with the cursor at the end.
    var value by remember(field) {
        val text = field.orEmpty()
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    val focus = remember { FocusRequester() }
    val send = {
        editText(value.text)
        // Without a known field the text is only appended, so the box starts over.
        if (field == null) value = TextFieldValue()
    }
    LaunchedEffect(Unit) { focus.requestFocus() }

    // At the top, so the phone's keyboard does not cover it.
    FloatingPanel("Escribir en la tele", close, Alignment.TopCenter) {
        Text(
            if (field != null) "Esto es lo que hay en la tele. Corrígelo y envía."
            else "Selecciona un campo de texto en la tele; lo que envíes se añade a lo que haya.",
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value,
            { value = it },
            Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = { Text("Texto") },
            trailingIcon = if (value.text.isEmpty()) null else {
                { IconButton({ value = TextFieldValue() }) { Icon(Icons.Rounded.Close, "Vaciar el cuadro") } }
            },
            shape = MaterialTheme.shapes.large,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
        )
        // An empty box is a valid edit: it clears the TV field.
        Button({ send() }, Modifier.fillMaxWidth().height(52.dp), enabled = field != null || value.text.isNotEmpty()) {
            Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(18.dp))
            Text("Enviar", Modifier.padding(start = 8.dp))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            if (searchYouTube != null) {
                FilledTonalButton(
                    {
                        searchYouTube(value.text)
                        close()
                    },
                    Modifier.weight(1f),
                    enabled = value.text.isNotBlank(),
                ) { Text("Buscar en YouTube", maxLines = 1) }
            }
            FilledTonalButton({ sendKey(RemoteKeyCode.KEYCODE_ENTER) }, if (searchYouTube == null) Modifier.weight(1f) else Modifier) {
                Text("Enter")
            }
        }
        TextButton(close, Modifier.align(Alignment.End)) { Text("Cerrar") }
    }
}
