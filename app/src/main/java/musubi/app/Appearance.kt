package musubi.app

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** One row that says the current look and opens the sheet that changes it. */
@Composable
fun AppearanceRow(settings: Settings) {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier.heightIn(min = 68.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(32.dp).background(Color(settings.accent), CircleShape))
            Column(Modifier.weight(1f)) {
                Text("Tema y color", style = MaterialTheme.typography.titleSmall)
                val family = styleOf(settings.accent)?.title ?: "De imagen"
                Text(
                    "${settings.theme.title} · $family · ${hueName(settings.accent)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
    }
    if (open) {
        FloatingPanel("Apariencia", { open = false }) {
            ThemeControl(settings.theme, settings::chooseTheme)
            AccentPicker(settings.accent, settings::chooseAccent)
        }
    }
}

private val themeIcons = mapOf(
    ThemeChoice.SYSTEM to Icons.Rounded.BrightnessAuto,
    ThemeChoice.LIGHT to Icons.Rounded.LightMode,
    ThemeChoice.DARK to Icons.Rounded.DarkMode,
)

/** A segmented control whose marker slides to the choice. */
@Composable
private fun ThemeControl(selected: ThemeChoice, choose: (ThemeChoice) -> Unit) = BoxWithConstraints(
    Modifier.fillMaxWidth().height(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .padding(4.dp),
) {
    val width = maxWidth / ThemeChoice.entries.size
    val at by animateDpAsState(width * selected.ordinal, label = "theme")
    Box(Modifier.offset(x = at).width(width).fillMaxHeight().background(MaterialTheme.colorScheme.primaryContainer, CircleShape))
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        ThemeChoice.entries.forEach { choice ->
            val ink = if (choice == selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                    .selectable(choice == selected, role = Role.RadioButton) { choose(choice) },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(themeIcons.getValue(choice), null, Modifier.size(20.dp), ink)
                Text(choice.title, style = MaterialTheme.typography.labelMedium, color = ink)
            }
        }
    }
}
