package musubi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    settings: Settings,
    tv: SavedTv,
    rename: (String) -> Unit,
    infrared: Boolean,
    /** Null on phones without an emitter. */
    useInfrared: ((Boolean) -> Unit)?,
    changeBrand: () -> Unit,
    add: () -> Unit,
    copyLog: (() -> Unit)?,
    disconnect: (() -> Unit)?,
    forget: () -> Unit,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Section("Televisor")
        Group {
            if (useInfrared != null) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Wi-Fi" to false, "Infrarrojos" to true).forEachIndexed { index, (label, value) ->
                        SegmentedButton(
                            selected = infrared == value,
                            onClick = { if (infrared != value) useInfrared(value) },
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                        ) { Text(label) }
                    }
                }
            }
            OutlinedTextField(
                tv.alias,
                rename,
                Modifier.fillMaxWidth(),
                label = { Text("Nombre") },
                placeholder = { Text(tv.copy(alias = "").label) },
                singleLine = true,
            )
            if (infrared) {
                tv.brand?.let { brand ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Marca: ${brand.title}", Modifier.weight(1f))
                        // What the TV reports about itself needs no correcting.
                        if (tv.vendor?.let(::brandOf) == null) TextButton(changeBrand) { Text("Cambiar") }
                    }
                }
                Text(
                    "Apunta el celular al televisor. No hay teclado, nivel de volumen ni aviso de conexión.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                tv.vendor?.let { Text("La tele informa: $it", style = MaterialTheme.typography.bodySmall) }
                Toggle("Reconectar automáticamente", settings.reconnect, settings::setReconnectEnabled)
            }
            TextButton(add) { Text("Agregar televisor") }
            if (copyLog != null) TextButton(copyLog) { Text("Copiar registro de conexión") }
        }

        Section("Apariencia")
        Group {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeChoice.entries.forEachIndexed { index, choice ->
                    SegmentedButton(
                        selected = settings.theme == choice,
                        onClick = { settings.chooseTheme(choice) },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeChoice.entries.size),
                    ) { Text(choice.title) }
                }
            }
            Text("Color", Modifier.padding(top = 16.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
            AccentPicker(settings.accent, settings::chooseAccent)
        }

        Section("Apps")
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val shown = settings.appOrder.count { it !in settings.hiddenApps }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
                Text(
                    "$shown / ${settings.appOrder.size} activas",
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                settings::resetApps,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) {
                Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
                Text("Restablecer", Modifier.padding(start = 6.dp))
            }
        }
        Group(padding = 0.dp) {
            AppList(settings.appOrder, settings.hiddenApps, settings::showApp, settings::moveApp)
        }

        Section("Actualizaciones")
        Group { UpdateSection() }

        Spacer(Modifier.height(24.dp))
        Group(padding = 0.dp) {
            if (disconnect != null) {
                Action("Desconectar", MaterialTheme.colorScheme.onSurface, disconnect)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Action("Olvidar televisor", MaterialTheme.colorScheme.error) { confirming = true }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("¿Olvidar ${tv.label}?") },
            text = { Text("Para volver a controlarlo tendrás que agregarlo de nuevo.") },
            confirmButton = {
                TextButton({
                    confirming = false
                    forget()
                }) { Text("Olvidar") }
            },
            dismissButton = { TextButton({ confirming = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Section(title: String) = Text(
    title,
    Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.primary,
)

/** An inset group: one raised surface holds everything a section controls. */
@Composable
private fun Group(padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(20.dp))
        .padding(padding),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    content = content,
)

@Composable
private fun Action(label: String, color: Color, act: () -> Unit) = TextButton(
    act,
    Modifier.fillMaxWidth().heightIn(min = 56.dp),
    shape = RoundedCornerShape(20.dp),
    colors = ButtonDefaults.textButtonColors(contentColor = color),
) { Text(label) }

/** The whole row is the switch, so it is easy to hit and reads as one control. */
@Composable
private fun Toggle(label: String, checked: Boolean, change: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = change),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f))
    Switch(checked, onCheckedChange = null, colors = accentSwitchColors())
}

@Composable
fun accentSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
    checkedThumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
    checkedBorderColor = MaterialTheme.colorScheme.inversePrimary,
)
