package musubi.app

import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.Role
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

        Section("Volumen")
        Row(Modifier.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(12.dp)) {
            VolumeStyle("Botones", "Toca + y −", false, settings, Modifier.weight(1f))
            VolumeStyle("Deslizable", "Arrastra el dedo", true, settings, Modifier.weight(1f))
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

/** One way of changing the volume, with a small drawing of the control it puts on the remote. */
@Composable
private fun VolumeStyle(title: String, hint: String, scroll: Boolean, settings: Settings, modifier: Modifier) {
    val chosen = settings.volumeScroll == scroll
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.clip(MaterialTheme.shapes.large)
            .selectable(chosen, role = Role.RadioButton) { settings.chooseVolumeScroll(scroll) },
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) colors.primary else colors.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(44.dp, 96.dp).clip(CircleShape).background(colors.secondaryContainer)) {
                val ink = colors.onSecondaryContainer
                if (scroll) {
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(56.dp).background(colors.primary.copy(alpha = 0.3f)))
                    Icon(Icons.Rounded.KeyboardArrowUp, null, Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(20.dp), ink)
                    Box(Modifier.align(Alignment.Center).size(16.dp, 2.dp).background(ink, CircleShape))
                    Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(20.dp), ink)
                } else {
                    Icon(Icons.Rounded.Add, null, Modifier.align(Alignment.TopCenter).padding(top = 10.dp).size(22.dp), ink)
                    Icon(Icons.Rounded.Remove, null, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(22.dp), ink)
                }
            }
            Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                if (chosen) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp), colors.primary)
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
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
