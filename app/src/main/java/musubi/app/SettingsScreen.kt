package musubi.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    settings: Settings,
    tvName: String,
    defaultName: String,
    rename: (String) -> Unit,
    disconnect: (() -> Unit)?,
    forget: () -> Unit,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Section("Televisor")
        OutlinedTextField(
            tvName,
            rename,
            Modifier.fillMaxWidth(),
            label = { Text("Nombre") },
            placeholder = { Text(defaultName) },
            singleLine = true,
        )
        Toggle("Reconectar automáticamente", settings.reconnect, settings::setReconnectEnabled)

        Section("Apariencia")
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

        Section("Apps")
        Text(
            "Marca las que quieras ver y ordénalas con las flechas.",
            style = MaterialTheme.typography.bodySmall,
        )
        settings.appOrder.forEachIndexed { index, name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val visible = name !in settings.hiddenApps
                Row(
                    Modifier.weight(1f).heightIn(min = 56.dp)
                        .toggleable(visible, role = Role.Checkbox) { settings.showApp(name, it) },
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        visible,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primaryContainer,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ).copy(checkedBorderColor = MaterialTheme.colorScheme.inversePrimary),
                    )
                    Text(name)
                }
                IconButton({ settings.moveApp(name, -1) }, enabled = index > 0) {
                    Icon(Icons.Filled.KeyboardArrowUp, "Subir $name")
                }
                IconButton({ settings.moveApp(name, 1) }, enabled = index < settings.appOrder.lastIndex) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Bajar $name")
                }
            }
        }

        Section("Actualizaciones")
        UpdateSection()

        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        if (disconnect != null) OutlinedButton(disconnect, Modifier.fillMaxWidth()) { Text("Desconectar") }
        TextButton({ confirming = true }, Modifier.fillMaxWidth()) {
            Text("Olvidar televisor", color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("¿Olvidar el televisor?") },
            text = { Text("Para volver a controlarlo tendrás que emparejar con un código nuevo.") },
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
    Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.primary,
)

/** The whole row is the switch, so it is easy to hit and reads as one control. */
@Composable
private fun Toggle(label: String, checked: Boolean, change: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = change),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f))
    Switch(
        checked,
        onCheckedChange = null,
        colors = SwitchDefaults.colors(
            checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
            checkedThumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
            checkedBorderColor = MaterialTheme.colorScheme.inversePrimary,
        ),
    )
}
