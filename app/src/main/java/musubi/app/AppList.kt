package musubi.app

import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/**
 * The apps as rows of one surface: drag the handle to reorder, switch to show or hide.
 * shortcut: dragging does not scroll the screen; add that if the list ever outgrows it.
 */
@Composable
fun AppList(
    order: List<String>,
    hidden: Set<String>,
    show: (String, Boolean) -> Unit,
    move: (String, Int) -> Unit,
) {
    var dragged by remember { mutableStateOf<String?>(null) }
    // The row that was let go keeps drawing above the others while it settles.
    var lifted by remember { mutableStateOf<String?>(null) }
    var rowHeight by remember { mutableIntStateOf(0) }
    // Pixels between the finger and the place the dragged row occupies.
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOrder by rememberUpdatedState(order)

    fun release() {
        dragged = null
        scope.launch {
            offset.animateTo(0f)
            lifted = null
        }
    }

    LookaheadScope {
        Column {
            order.forEachIndexed { index, name ->
                key(name) {
                    val app = tvApps.first { it.name == name }
                    val visible = name !in hidden
                    val held = dragged == name
                    val elevation by animateDpAsState(if (held) 8.dp else 0.dp, label = "elevation")
                    Surface(
                        modifier = Modifier
                            .zIndex(if (lifted == name) 1f else 0f)
                            // The dragged row follows the finger; the others glide to their new place.
                            .then(if (lifted == name) Modifier else Modifier.animateBounds(this@LookaheadScope))
                            .graphicsLayer { translationY = if (lifted == name) offset.value else 0f }
                            .onSizeChanged { rowHeight = it.height },
                        color = if (held) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
                        shape = RoundedCornerShape(if (held) 12.dp else 0.dp),
                        shadowElevation = elevation,
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(48.dp).pointerInput(name) {
                                    detectDragGestures(
                                        onDragStart = {
                                            scope.launch { offset.snapTo(0f) }
                                            dragged = name
                                            lifted = name
                                        },
                                        onDragEnd = ::release,
                                        onDragCancel = ::release,
                                    ) { change, amount ->
                                        change.consume()
                                        scope.launch {
                                            val at = currentOrder.indexOf(name)
                                            val total = offset.value + amount.y
                                            val steps = dragSteps(total, rowHeight, at, currentOrder.size)
                                            if (steps != 0) move(name, steps)
                                            offset.snapTo(total - steps * rowHeight)
                                        }
                                    }
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.DragIndicator,
                                    "Arrastrar para reordenar $name",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 68.dp)
                                    .toggleable(visible, role = Role.Switch) { show(name, it) }
                                    // Dragging is not available to a screen reader.
                                    .semantics {
                                        customActions = listOf(
                                            CustomAccessibilityAction("Subir") { move(name, -1); true },
                                            CustomAccessibilityAction("Bajar") { move(name, 1); true },
                                        )
                                    }
                                    .padding(end = 16.dp, top = 8.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val dim = if (visible) 1f else 0.45f
                                AppIcon(app, Modifier.alpha(dim))
                                Column(Modifier.weight(1f).alpha(dim)) {
                                    Text(name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Posición ${index + 1}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(visible, onCheckedChange = null, colors = accentSwitchColors())
                            }
                        }
                    }
                    if (index < order.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

/** The tile of the Apps tab, small enough to anchor a row. */
@Composable
private fun AppIcon(app: TvApp, modifier: Modifier) = Surface(
    modifier = modifier.size(40.dp),
    shape = RoundedCornerShape(10.dp),
    color = app.brand,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Box(contentAlignment = Alignment.Center) {
        app.logo?.let { Icon(painterResource(it), null, Modifier.size((app.logoSize * 0.44f).dp), app.tint) }
    }
}
