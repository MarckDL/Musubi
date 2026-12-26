package musubi.app

import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import musubi.protocol.LinkState

@Composable
fun SettingsScreen(vm: RemoteViewModel, link: LinkState, copyLog: () -> Unit) {
    val settings = vm.settings
    val tv = vm.current ?: return
    var confirming by rememberSaveable { mutableStateOf(false) }
    var connecting by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Section("Televisores")
        TvCarousel(
            vm.tvs,
            tv.id,
            link,
            vm.infrared,
            select = vm::select,
            // The sheets act on the selected TV, so another card is selected first.
            connection = {
                if (it != tv.id) vm.select(it)
                connecting = true
            },
            options = {
                if (it != tv.id) vm.select(it)
                editing = true
            },
            add = { vm.startAdding() },
        )

        Section("Apariencia")
        AppearanceRow(settings)

        Section("Control")
        Group(padding = 0.dp) {
            Row(
                Modifier.fillMaxWidth()
                    .toggleable(settings.volumeScroll, role = Role.Switch, onValueChange = settings::chooseVolumeScroll)
                    .padding(16.dp),
                Arrangement.spacedBy(16.dp),
                Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Volumen deslizable", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Desliza el dedo en VOL en lugar de tocar + y −.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(settings.volumeScroll, null)
            }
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
            Action("Olvidar ${tv.label}", MaterialTheme.colorScheme.error) { confirming = true }
        }
    }
    if (connecting) {
        ConnectionMenu(tv, vm.infrared, vm.hasInfrared && tv.mayUseInfrared, {
            connecting = false
            if (it != vm.infrared) vm.useInfrared(it)
        }) { connecting = false }
    }
    if (editing) TvOptionsSheet(vm, tv, link, copyLog) { editing = false }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("¿Olvidar ${tv.label}?") },
            text = { Text("Para volver a controlarlo tendrás que agregarlo de nuevo.") },
            confirmButton = {
                TextButton({
                    confirming = false
                    vm.forget()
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

@Composable
fun accentSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
    checkedThumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
    checkedBorderColor = MaterialTheme.colorScheme.inversePrimary,
)
