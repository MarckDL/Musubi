package musubi.app

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import musubi.protocol.LinkState
import musubi.protocol.holdKey
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode

/** What holding the button does. */
private enum class Hold { NONE, REPEAT, LONG_PRESS }

@Composable
fun RemoteScreen(link: LinkState, send: (RemoteKeyCode, RemoteDirection) -> Unit) {
    val connected = link as? LinkState.Connected

    @Composable
    fun Key(
        key: RemoteKeyCode,
        description: String,
        icon: ImageVector? = null,
        hold: Hold = Hold.NONE,
        size: Dp = 64.dp,
        primary: Boolean = false,
    ) = RemoteButton(description, icon, hold, size, primary, connected != null) { send(key, it) }

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spread {
            Key(RemoteKeyCode.KEYCODE_POWER, "Encender o apagar", Icons.Filled.PowerSettingsNew)
            Text(volumeText(connected), style = MaterialTheme.typography.titleMedium)
            Key(RemoteKeyCode.KEYCODE_TV_INPUT, "Cambiar entrada", Icons.Filled.Input)
        }

        Key(RemoteKeyCode.KEYCODE_DPAD_UP, "Arriba", Icons.Filled.KeyboardArrowUp, Hold.REPEAT, 76.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Key(RemoteKeyCode.KEYCODE_DPAD_LEFT, "Izquierda", Icons.Filled.KeyboardArrowLeft, Hold.REPEAT, 76.dp)
            Key(RemoteKeyCode.KEYCODE_DPAD_CENTER, "OK", hold = Hold.LONG_PRESS, size = 76.dp, primary = true)
            Key(RemoteKeyCode.KEYCODE_DPAD_RIGHT, "Derecha", Icons.Filled.KeyboardArrowRight, Hold.REPEAT, 76.dp)
        }
        Key(RemoteKeyCode.KEYCODE_DPAD_DOWN, "Abajo", Icons.Filled.KeyboardArrowDown, Hold.REPEAT, 76.dp)

        Spread {
            Key(RemoteKeyCode.KEYCODE_BACK, "Atrás", Icons.AutoMirrored.Filled.ArrowBack)
            Key(RemoteKeyCode.KEYCODE_HOME, "Inicio", Icons.Filled.Home)
            Key(RemoteKeyCode.KEYCODE_VOLUME_MUTE, "Silenciar", Icons.AutoMirrored.Filled.VolumeOff)
        }
        Spread {
            Key(RemoteKeyCode.KEYCODE_VOLUME_DOWN, "Bajar volumen", Icons.AutoMirrored.Filled.VolumeDown, Hold.REPEAT)
            Key(RemoteKeyCode.KEYCODE_VOLUME_UP, "Subir volumen", Icons.AutoMirrored.Filled.VolumeUp, Hold.REPEAT)
            Key(RemoteKeyCode.KEYCODE_CHANNEL_DOWN, "Canal anterior", hold = Hold.REPEAT)
            Key(RemoteKeyCode.KEYCODE_CHANNEL_UP, "Canal siguiente", hold = Hold.REPEAT)
        }
        Spread {
            Key(RemoteKeyCode.KEYCODE_MEDIA_PREVIOUS, "Anterior", Icons.Filled.SkipPrevious, size = 56.dp)
            Key(RemoteKeyCode.KEYCODE_MEDIA_REWIND, "Retroceder", Icons.Filled.FastRewind, size = 56.dp)
            Key(RemoteKeyCode.KEYCODE_MEDIA_PLAY_PAUSE, "Reproducir o pausar", Icons.Filled.PlayArrow, size = 56.dp)
            Key(RemoteKeyCode.KEYCODE_MEDIA_STOP, "Detener", Icons.Filled.Stop, size = 56.dp)
            Key(RemoteKeyCode.KEYCODE_MEDIA_FAST_FORWARD, "Adelantar", Icons.Filled.FastForward, size = 56.dp)
            Key(RemoteKeyCode.KEYCODE_MEDIA_NEXT, "Siguiente", Icons.Filled.SkipNext, size = 56.dp)
        }
    }
}

@Composable
private fun Spread(content: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceEvenly,
    verticalAlignment = Alignment.CenterVertically,
) { content() }

private fun volumeText(state: LinkState.Connected?): String {
    val volume = state?.volume ?: return "Volumen —"
    return if (volume.muted) "Silenciado" else "Volumen ${volume.level}/${volume.max}"
}

/** A real Button, so screen readers work; holding it is observed through its press interactions. */
@Composable
private fun RemoteButton(
    description: String,
    icon: ImageVector?,
    hold: Hold,
    size: Dp,
    primary: Boolean,
    enabled: Boolean,
    send: (RemoteDirection) -> Unit,
) {
    val view = LocalView.current
    val interactions = remember { MutableInteractionSource() }
    val held = remember { mutableStateOf(false) }
    val currentSend by rememberUpdatedState(send)

    LaunchedEffect(interactions, hold) {
        var press: Job? = null
        coroutineScope {
            interactions.interactions.collect {
                press?.cancel()
                if (it is PressInteraction.Press) {
                    held.value = false
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (hold != Hold.NONE) {
                        press = launch {
                            holdKey(hold == Hold.LONG_PRESS, { held.value = true }) { d -> currentSend(d) }
                        }
                    }
                }
            }
        }
    }

    val onClick = {
        // The click that ends a hold must not send one more press.
        if (!held.value) send(RemoteDirection.SHORT)
        held.value = false
    }
    val label: @Composable () -> Unit = {
        if (icon != null) {
            Icon(icon, description, Modifier.size(28.dp))
        } else {
            // Channel buttons have no icon of their own.
            Text(
                when (description) {
                    "Canal anterior" -> "CH−"
                    "Canal siguiente" -> "CH+"
                    else -> description
                },
            )
        }
    }
    val modifier = Modifier.size(size)
    val padding = PaddingValues(0.dp)
    if (primary) {
        Button(onClick, modifier, enabled, CircleShape, ButtonDefaults.buttonColors(), contentPadding = padding,
            interactionSource = interactions) { label() }
    } else {
        FilledTonalButton(onClick, modifier, enabled, CircleShape, contentPadding = padding,
            interactionSource = interactions) { label() }
    }
}
