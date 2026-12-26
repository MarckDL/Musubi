package musubi.app

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import musubi.protocol.Touchpad
import remote.Remotemessage.RemoteKeyCode

@Composable
fun TouchpadScreen(enabled: Boolean, send: (RemoteKeyCode) -> Unit) {
    val current by rememberUpdatedState { key: RemoteKeyCode ->
        if (enabled) {
            send(key)
        }
    }

    Surface(
        Modifier.fillMaxWidth().height(500.dp)
            .semantics {
                contentDescription = "Touchpad. Toca para confirmar; las flechas están en Control."
                onClick { current(RemoteKeyCode.KEYCODE_DPAD_CENTER); true }
            }
            .pointerInput(Unit) { detectTapGestures { current(RemoteKeyCode.KEYCODE_DPAD_CENTER) } }
            .pointerInput(Unit) {
                val pad = Touchpad(step = 48.dp.toPx())
                detectDragGestures(onDragEnd = pad::reset, onDragCancel = pad::reset) { change, amount ->
                    change.consume()
                    pad.drag(amount.x, amount.y)?.let { current(it) }
                }
            },
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.TouchApp, null, Modifier.size(56.dp), MaterialTheme.colorScheme.tertiary)
            Text("Desliza para moverte · toca para OK", Modifier.padding(top = 12.dp))
        }
    }
    // Leaving a screen is what a swipe cannot do.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Shortcut("Atrás", Icons.AutoMirrored.Rounded.ArrowBack, enabled) { send(RemoteKeyCode.KEYCODE_BACK) }
        Shortcut("Inicio", Icons.Rounded.Home, enabled) { send(RemoteKeyCode.KEYCODE_HOME) }
    }
}

@Composable
private fun RowScope.Shortcut(label: String, icon: ImageVector, enabled: Boolean, press: () -> Unit) = FilledTonalButton(
    press,
    Modifier.weight(1f).height(64.dp),
    enabled,
) {
    Icon(icon, null)
    Text(label, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleSmall)
}
