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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.setValue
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
fun RemoteScreen(
    link: LinkState,
    openKeyboard: () -> Unit,
    launch: (String) -> Unit,
    send: (RemoteKeyCode, RemoteDirection) -> Unit,
) {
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
            InputMenu(connected != null, launch) { send(it, RemoteDirection.SHORT) }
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
        // OK already pauses and resumes; arrows seek. On this TV fast-forward plays at 2x.
        Spread {
            Key(RemoteKeyCode.KEYCODE_MEDIA_FAST_FORWARD, "Velocidad 2×")
            FilledTonalButton(
                openKeyboard, Modifier.size(64.dp), connected != null, CircleShape, contentPadding = PaddingValues(0.dp),
            ) { Icon(Icons.Filled.Keyboard, "Teclado", Modifier.size(28.dp)) }
        }
    }
}

// The TV's remote service drops the input key codes and its input panel cannot be opened from the
// network, so this lists its inputs by id (read from this TV) and opens their passthrough URI.
private fun passthrough(inputId: String) = "content://android.media.tv/passthrough/" + inputId.replace("/", "%2F")

private const val VT = "com.vt.source.external/.hdmi.HdmiTvInputService/HW"

private val inputs = listOf(
    "HDMI 1" to passthrough(VT + "2"),
    "HDMI 2" to passthrough(VT + "3"),
    "HDMI 3" to passthrough(VT + "4"),
    "AV" to passthrough("com.vt.source.external/.composite.CompositeTvInputService/HW5"),
    "AirPlay" to passthrough("com.mediatek.AirplayAPK/.AirPlayTvInputService"),
)

@Composable
private fun InputMenu(enabled: Boolean, launch: (String) -> Unit, sendKey: (RemoteKeyCode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(
            { open = true }, Modifier.size(64.dp), enabled, CircleShape, contentPadding = PaddingValues(0.dp),
        ) { Icon(Icons.Filled.Input, "Cambiar entrada", Modifier.size(28.dp)) }
        DropdownMenu(open, { open = false }) {
            @Composable
            fun Option(name: String, choose: () -> Unit) = DropdownMenuItem(
                { Text(name) },
                {
                    open = false
                    choose()
                },
            )
            Option("Inicio de Google TV") { sendKey(RemoteKeyCode.KEYCODE_HOME) }
            // Android's standard channel list URI; the TV key is dropped like the input keys.
            Option("TV (canales)") { launch("content://android.media.tv/channel") }
            inputs.forEach { (name, link) -> Option(name) { launch(link) } }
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
            // Channel and speed buttons are labelled with text.
            Text(
                when (description) {
                    "Canal anterior" -> "CH−"
                    "Canal siguiente" -> "CH+"
                    "Velocidad 2×" -> "2×"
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
