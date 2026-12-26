package musubi.app

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.rounded.SettingsInputHdmi
import androidx.compose.material.icons.rounded.SettingsInputComponent
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Airplay
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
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
    infrared: Boolean = false,
    /** An LG TV lists its own inputs. */
    webOs: Boolean = false,
    /** The TV is not connected but power can still wake it. */
    canWake: Boolean = false,
    /** Null by infrared, which carries no audio. */
    talk: (() -> Unit)? = null,
    volumeScroll: Boolean = false,
) {
    val connected = link as? LinkState.Connected
    val enabled = infrared || connected != null
    var typingNumber by remember { mutableStateOf(false) }

    @Composable
    fun Key(
        key: RemoteKeyCode,
        description: String,
        icon: ImageVector? = null,
        modifier: Modifier = Modifier.size(64.dp),
        hold: Hold = Hold.NONE,
        text: String? = null,
        colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
        usable: Boolean = enabled,
    ) = RemoteButton(description, icon, text, hold, modifier, colors, usable) { send(key, it) }

    /** A button that sits on a surface drawn behind it. */
    @Composable
    fun flat() = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSecondaryContainer)

    @Composable
    fun Pill(buttons: @Composable ColumnScope.(Modifier) -> Unit) = Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = CircleShape,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            buttons(Modifier.size(80.dp))
        }
    }

    Column(
        Modifier.fillMaxWidth(),
        // Tight enough for the whole remote to fit a common phone without scrolling.
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spread {
            Key(
                RemoteKeyCode.KEYCODE_POWER, "Encender o apagar", Icons.Rounded.PowerSettingsNew,
                colors = ButtonDefaults.filledTonalButtonColors(
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer,
                ),
                usable = enabled || canWake,
            )
            // Infrared hears nothing back, so there is no level to show.
            Text(if (infrared) "" else volumeText(connected), style = MaterialTheme.typography.titleMedium)
            // By infrared the TV's own input panel opens, which the network cannot do.
            if (infrared) {
                Key(RemoteKeyCode.KEYCODE_TV_INPUT, "Cambiar entrada", Icons.AutoMirrored.Rounded.Input)
            } else {
                val options = if (webOs) connected?.inputs.orEmpty().map { it.title to "input:${it.id}" } else googleInputs
                InputMenu(enabled, if (webOs) "Inicio" else "Inicio de Google TV", options, launch) {
                    send(it, RemoteDirection.SHORT)
                }
            }
        }

        // The direction wheel: four arrows on a disc with OK in the middle.
        Box(Modifier.size(272.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)) {
            @Composable
            fun Arrow(key: RemoteKeyCode, name: String, icon: ImageVector, at: Alignment) =
                Key(key, name, icon, Modifier.align(at).size(84.dp), Hold.REPEAT, colors = flat())
            Arrow(RemoteKeyCode.KEYCODE_DPAD_UP, "Arriba", Icons.Rounded.KeyboardArrowUp, Alignment.TopCenter)
            Arrow(RemoteKeyCode.KEYCODE_DPAD_LEFT, "Izquierda", Icons.AutoMirrored.Rounded.KeyboardArrowLeft, Alignment.CenterStart)
            Arrow(RemoteKeyCode.KEYCODE_DPAD_RIGHT, "Derecha", Icons.AutoMirrored.Rounded.KeyboardArrowRight, Alignment.CenterEnd)
            Arrow(RemoteKeyCode.KEYCODE_DPAD_DOWN, "Abajo", Icons.Rounded.KeyboardArrowDown, Alignment.BottomCenter)
            Key(
                RemoteKeyCode.KEYCODE_DPAD_CENTER, "OK",
                modifier = Modifier.align(Alignment.Center).size(108.dp)
                    .border(2.dp, MaterialTheme.colorScheme.inversePrimary, CircleShape), hold = Hold.LONG_PRESS, text = "OK",
                colors = ButtonDefaults.buttonColors(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }

        Spread {
            Key(RemoteKeyCode.KEYCODE_BACK, "Atrás", Icons.AutoMirrored.Rounded.ArrowBack)
            Key(RemoteKeyCode.KEYCODE_HOME, "Inicio", Icons.Rounded.Home)
            if (talk != null) {
                FilledTonalButton(
                    talk, Modifier.size(64.dp), enabled, CircleShape, contentPadding = PaddingValues(0.dp),
                ) { Icon(Icons.Rounded.Mic, "Hablar al televisor", Modifier.size(28.dp)) }
            }
            if (infrared) {
                Key(RemoteKeyCode.KEYCODE_MENU, "Menú", Icons.Rounded.Menu)
            } else {
                FilledTonalButton(
                    openKeyboard, Modifier.size(64.dp), enabled, CircleShape, contentPadding = PaddingValues(0.dp),
                ) { Icon(Icons.Rounded.Keyboard, "Teclado", Modifier.size(28.dp)) }
            }
        }

        Spread {
            if (volumeScroll) {
                val volume = connected?.volume
                val level = volume?.takeIf { it.max > 0 }?.let { if (it.muted) 0f else it.level.toFloat() / it.max }
                VolumeWheel(enabled, level, volume?.level) { up ->
                    send(if (up) RemoteKeyCode.KEYCODE_VOLUME_UP else RemoteKeyCode.KEYCODE_VOLUME_DOWN, RemoteDirection.SHORT)
                }
            } else {
                Pill {
                    Key(RemoteKeyCode.KEYCODE_VOLUME_UP, "Subir volumen", Icons.Rounded.Add, it, Hold.REPEAT, colors = flat())
                    Text("VOL", style = MaterialTheme.typography.labelMedium)
                    Key(RemoteKeyCode.KEYCODE_VOLUME_DOWN, "Bajar volumen", Icons.Rounded.Remove, it, Hold.REPEAT, colors = flat())
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val small = Modifier.size(56.dp)
                Key(RemoteKeyCode.KEYCODE_VOLUME_MUTE, "Silenciar", Icons.AutoMirrored.Rounded.VolumeOff, small)
                // OK already pauses and resumes; arrows seek. On this TV fast-forward plays at 2x.
                Key(RemoteKeyCode.KEYCODE_MEDIA_FAST_FORWARD, "Velocidad 2×", modifier = small, text = "2×")
                FilledTonalButton(
                    { typingNumber = true }, small, enabled, CircleShape, contentPadding = PaddingValues(0.dp),
                ) { Icon(Icons.Rounded.Dialpad, "Marcar un canal", Modifier.size(28.dp)) }
            }
            Pill {
                Key(RemoteKeyCode.KEYCODE_CHANNEL_UP, "Canal siguiente", Icons.Rounded.KeyboardArrowUp, it, Hold.REPEAT, colors = flat())
                Text("CH", style = MaterialTheme.typography.labelMedium)
                Key(RemoteKeyCode.KEYCODE_CHANNEL_DOWN, "Canal anterior", Icons.Rounded.KeyboardArrowDown, it, Hold.REPEAT, colors = flat())
            }
        }
    }
    if (typingNumber) NumberPad({ send(it, RemoteDirection.SHORT) }) { typingNumber = false }
}

// The TV's remote service drops the input key codes and its input panel cannot be opened from the
// network, so this lists its inputs by id (read from this TV) and opens their passthrough URI.
private fun passthrough(inputId: String) = "content://android.media.tv/passthrough/" + inputId.replace("/", "%2F")

private const val VT = "com.vt.source.external/.hdmi.HdmiTvInputService/HW"

private val googleInputs = listOf(
    // Android's standard channel list URI; the TV key is dropped like the input keys.
    "TV (canales)" to "content://android.media.tv/channel",
    "HDMI 1" to passthrough(VT + "2"),
    "HDMI 2" to passthrough(VT + "3"),
    "HDMI 3" to passthrough(VT + "4"),
    "AV" to passthrough("com.vt.source.external/.composite.CompositeTvInputService/HW5"),
    "AirPlay" to passthrough("com.mediatek.AirplayAPK/.AirPlayTvInputService"),
)

@Composable
private fun InputMenu(
    enabled: Boolean,
    home: String,
    inputs: List<Pair<String, String>>,
    launch: (String) -> Unit,
    sendKey: (RemoteKeyCode) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(
            { open = true }, Modifier.size(64.dp), enabled, CircleShape, contentPadding = PaddingValues(0.dp),
        ) { Icon(Icons.AutoMirrored.Rounded.Input, "Cambiar entrada", Modifier.size(28.dp)) }
        if (open) {
            FloatingPanel("Cambiar entrada", { open = false }) {
                val all = listOf(home to null) + inputs
                all.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { (name, link) ->
                            InputCard(name, if (link == null) Icons.Rounded.Home else inputIcon(name), Modifier.weight(1f)) {
                                open = false
                                if (link == null) sendKey(RemoteKeyCode.KEYCODE_HOME) else launch(link)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                TextButton({ open = false }, Modifier.align(Alignment.End)) { Text("Cerrar") }
            }
        }
    }
}

/** A picture for an input, from its name: an LG TV names its own. */
private fun inputIcon(name: String) = when {
    name.contains("HDMI", ignoreCase = true) -> Icons.Rounded.SettingsInputHdmi
    name.startsWith("TV", ignoreCase = true) -> Icons.Rounded.LiveTv
    name.contains("AirPlay", ignoreCase = true) -> Icons.Rounded.Airplay
    else -> Icons.Rounded.SettingsInputComponent
}

@Composable
private fun InputCard(name: String, icon: ImageVector, modifier: Modifier, choose: () -> Unit) = Surface(
    onClick = choose,
    modifier = modifier.height(96.dp),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerHighest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column(Modifier.padding(8.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(32.dp), MaterialTheme.colorScheme.primary)
        Text(
            name,
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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
    text: String?,
    hold: Hold,
    modifier: Modifier,
    colors: ButtonColors,
    enabled: Boolean,
    send: (RemoteDirection) -> Unit,
) {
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
    Button(
        onClick, modifier, enabled, CircleShape, colors,
        contentPadding = PaddingValues(0.dp), interactionSource = interactions,
    ) {
        if (icon != null) {
            Icon(icon, description, Modifier.size(32.dp))
        } else {
            Text(
                text.orEmpty(),
                Modifier.semantics { contentDescription = description },
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}
