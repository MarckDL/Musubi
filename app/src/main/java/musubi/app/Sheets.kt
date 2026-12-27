package musubi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import musubi.protocol.LinkState

/** Wi-Fi or infrared for the selected TV, saying what each one gives. */
@Composable
fun ConnectionMenu(tv: SavedTv, infrared: Boolean, canInfrared: Boolean, choose: (Boolean) -> Unit, close: () -> Unit) =
    FloatingMenu(close) {
        Text(
            "Conexión de ${tv.label}",
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Mode(Icons.Rounded.Wifi, "Wi-Fi", "Teclado, apps y estado de la tele. Se empareja una vez.", !infrared) {
                choose(false)
            }
            if (canInfrared) {
                Mode(Icons.Rounded.SettingsRemote, "Infrarrojos", "Sin red: apunta a la tele. No avisa si recibió la orden.", infrared) {
                    choose(true)
                }
            }
        }
    }

@Composable
private fun Mode(icon: ImageVector, title: String, detail: String, on: Boolean, pick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
        .background(
            if (on) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        )
        .selectable(on, role = Role.RadioButton, onClick = pick)
        .heightIn(min = 80.dp).padding(16.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, null, Modifier.size(28.dp), MaterialTheme.colorScheme.tertiary)
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    RadioButton(on, onClick = null)
}

/** What belongs to the selected TV alone. */
@Composable
fun TvOptionsSheet(vm: RemoteViewModel, tv: SavedTv, link: LinkState, copyLog: () -> Unit, close: () -> Unit) =
    FloatingPanel(tv.label, close) {
        OutlinedTextField(
            tv.alias,
            vm::rename,
            Modifier.fillMaxWidth(),
            label = { Text("Nombre") },
            placeholder = { Text(tv.copy(alias = "").label) },
            singleLine = true,
        )
        if (vm.infrared) {
            tv.brand?.let { brand ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Marca: ${brand.title}", Modifier.weight(1f))
                    // What the TV reports about itself needs no correcting.
                    if (tv.vendor?.let(::brandOf) == null) {
                        TextButton({
                            close()
                            vm.askCurrentBrand()
                        }) { Text("Cambiar") }
                    }
                }
            }
        } else {
            tv.vendor?.let { Text("La tele informa: $it", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall) }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .toggleable(vm.settings.reconnect, role = Role.Switch, onValueChange = vm.settings::setReconnectEnabled),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Reconectar automáticamente", Modifier.weight(1f))
                Switch(vm.settings.reconnect, onCheckedChange = null, colors = accentSwitchColors())
            }
            // Settings has no status bar of its own, so a lost connection is retried from here.
            if (link !is LinkState.Connected) {
                TextButton({
                    close()
                    vm.reconnect()
                }) { Text("Reconectar ahora") }
            }
            if (link != LinkState.Stopped) {
                TextButton({
                    close()
                    vm.disconnect()
                }) { Text("Desconectar") }
            }
            if (tv.kind == TvKind.WEBOS) {
                Text(
                    if (tv.macs.isNotEmpty()) "Encendido por red: listo."
                    else "Encendido por red: la tele aún no dio su dirección.",
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (tv.kind == TvKind.WEBOS) TextButton(copyLog) { Text("Copiar registro de conexión") }
        }
    }
