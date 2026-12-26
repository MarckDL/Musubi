package musubi.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import remote.Remotemessage.RemoteKeyCode

private val key = Modifier.size(72.dp)

/** Digits to dial a channel; OK confirms it. */
@Composable
fun NumberPad(send: (RemoteKeyCode) -> Unit, close: () -> Unit) {
    // What was pressed so far, only to show it: each digit has already gone to the TV.
    var dialled by remember { mutableStateOf("") }
    val press = { digit: Int ->
        send(RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_0_VALUE + digit))
        dialled = (dialled + digit).takeLast(4)
    }
    FloatingPanel("Marcar canal", close) {
        Text(
            dialled.ifEmpty { "– – –" },
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.displayMedium,
            color = if (dialled.isEmpty()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
        )
        listOf(1..3, 4..6, 7..9).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { Digit(it, press) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Spacer(key)
            Digit(0, press)
            Button(
                {
                    send(RemoteKeyCode.KEYCODE_DPAD_CENTER)
                    close()
                },
                key,
                shape = CircleShape,
            ) { Text("OK") }
        }
        TextButton(close, Modifier.align(Alignment.End)) { Text("Cerrar") }
    }
}

@Composable
private fun Digit(digit: Int, press: (Int) -> Unit) = OutlinedButton({ press(digit) }, key, shape = CircleShape) {
    Text("$digit", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
}
