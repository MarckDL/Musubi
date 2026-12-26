package musubi.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

    AlertDialog(
        onDismissRequest = close,
        title = { Text("Escribir en el televisor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (field != null) "Esto es lo que hay en la tele. Corrígelo y envía."
                    else "Selecciona un campo de texto en la tele; lo que envíes se añade a lo que haya.",
                )
                OutlinedTextField(
                    value,
                    { value = it },
                    Modifier.focusRequester(focus),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
                Row {
                    if (searchYouTube != null) {
                        TextButton(
                            {
                                searchYouTube(value.text)
                                close()
                            },
                            enabled = value.text.isNotBlank(),
                        ) { Text("Buscar en YouTube") }
                    }
                    TextButton({ sendKey(RemoteKeyCode.KEYCODE_ENTER) }) { Text("Enter") }
                }
            }
        },
        confirmButton = {
            // An empty box is a valid edit: it clears the TV field.
            TextButton({ send() }, enabled = field != null || value.text.isNotEmpty()) { Text("Enviar") }
        },
        dismissButton = { TextButton(close) { Text("Cerrar") } },
    )
}
