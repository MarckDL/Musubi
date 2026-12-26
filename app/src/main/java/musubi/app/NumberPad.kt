package musubi.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import remote.Remotemessage.RemoteKeyCode

/** Digits to go to a channel by its number; it stays open until OK or closing. */
@Composable
fun NumberPad(send: (RemoteKeyCode) -> Unit, close: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Canal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1..3, 4..6, 7..9).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { Digit(it, Modifier.weight(1f), send) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.weight(1f))
                    Digit(0, Modifier.weight(1f), send)
                    FilledTonalButton(
                        {
                            send(RemoteKeyCode.KEYCODE_DPAD_CENTER)
                            close()
                        },
                        Modifier.weight(1f).height(56.dp),
                    ) { Text("OK") }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Cerrar") } },
    )
}

@Composable
private fun Digit(digit: Int, modifier: Modifier, send: (RemoteKeyCode) -> Unit) = FilledTonalButton(
    { send(RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_0_VALUE + digit)) },
    modifier.fillMaxWidth().height(56.dp),
) { Text("$digit", style = MaterialTheme.typography.titleLarge) }
