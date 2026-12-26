package musubi.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import musubi.protocol.LinkState

private val cardWidth = 232.dp
private val cardHeight = 264.dp

/**
 * The saved TVs side by side and a card to add another. There is one connection at a time, so only the
 * selected card can show a real state.
 */
@Composable
fun TvCarousel(
    tvs: List<SavedTv>,
    currentId: String?,
    link: LinkState,
    infrared: Boolean,
    select: (String) -> Unit,
    connection: (String) -> Unit,
    options: (String) -> Unit,
    add: () -> Unit,
) {
    // Opens on the selected TV.
    val state = rememberLazyListState(remember { tvs.indexOfFirst { it.id == currentId }.coerceAtLeast(0) })
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(tvs, key = { it.id }) { tv ->
            val current = tv.id == currentId
            TvCard(tv, current, if (current) link else null, current && infrared, { select(tv.id) }, {
                connection(tv.id)
            }) { options(tv.id) }
        }
        item {
            Surface(
                onClick = add,
                modifier = Modifier.width(132.dp).height(cardHeight),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.fillMaxHeight(), Arrangement.Center, Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(32.dp), MaterialTheme.colorScheme.tertiary)
                    Text("Agregar", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun TvCard(
    tv: SavedTv,
    current: Boolean,
    /** Null for a TV that is not the selected one. */
    link: LinkState?,
    infrared: Boolean,
    select: () -> Unit,
    connection: () -> Unit,
    options: () -> Unit,
) {
    val byInfrared = if (current) infrared else tv.infrared
    val (glow, status) = when {
        !current -> Glow.OFF to "Toca para usar"
        // Infrared hears nothing back: lit means ready to send, not that the TV is on.
        infrared -> Glow.ON to "Listo para apuntar"
        link is LinkState.Connected -> if (link.isOn) Glow.ON to "Conectado" else Glow.OFF to "En reposo"
        link == LinkState.Stopped -> Glow.OFF to "Desconectado"
        link is LinkState.Failed -> Glow.OFF to "Sin conexión"
        link == LinkState.Prompting -> Glow.PENDING to "Acepta en la tele"
        else -> Glow.PENDING to "Conectando…"
    }
    Surface(
        onClick = select,
        modifier = Modifier.width(cardWidth).heightIn(min = cardHeight).semantics { selected = current },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (current) 2.dp else 1.dp,
            if (current) MaterialTheme.colorScheme.inversePrimary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TvArt(glow)
            Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
            Text(tv.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                tv.brand?.title ?: tv.vendor ?: "Marca sin identificar",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AssistChip(
                    onClick = connection,
                    label = { Text(if (byInfrared) "Infrarrojos" else "Wi-Fi") },
                    leadingIcon = {
                        Icon(if (byInfrared) Icons.Rounded.SettingsRemote else Icons.Rounded.Wifi, null, Modifier.size(18.dp))
                    },
                    trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, "Cambiar conexión", Modifier.size(18.dp)) },
                )
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                IconButton(options) { Icon(Icons.Rounded.MoreHoriz, "Opciones de ${tv.label}") }
            }
        }
    }
}
