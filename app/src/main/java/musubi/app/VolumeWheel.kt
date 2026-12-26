package musubi.app

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Finger travel for one step of volume. */
private val STEP = 18.dp
private const val LIT_MS = 450L

/**
 * Whole steps in [travel] pixels and what is left over for the next movement. Positive is up, which
 * the screen measures as negative.
 */
internal fun volumeSteps(travel: Float, step: Float): Pair<Int, Float> {
    val steps = (-travel / step).toInt()
    return steps to travel + steps * step
}

/**
 * Slide up or down to change the volume; a tap on the upper or lower half moves one step. The strip
 * fills up to [level] (0 to 1) when the TV says it, and lights up towards where the finger is going.
 */
@Composable
fun VolumeWheel(enabled: Boolean, level: Float?, number: Int?, change: (up: Boolean) -> Unit) {
    val latest by rememberUpdatedState(change)
    val view = LocalView.current
    var travel by remember { mutableFloatStateOf(0f) }
    // The way of the latest step; counting them keeps the light on while the finger keeps moving.
    var goingUp by remember { mutableStateOf(true) }
    var stepCount by remember { mutableIntStateOf(0) }
    var moving by remember { mutableStateOf(false) }
    LaunchedEffect(stepCount) {
        if (stepCount == 0) return@LaunchedEffect
        moving = true
        delay(LIT_MS)
        moving = false
    }
    val light by animateFloatAsState(if (moving) 1f else 0f, tween(if (moving) 80 else 350), label = "light")
    val fill by animateFloatAsState(level ?: 0f, label = "level")
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSecondaryContainer
    val press = { up: Boolean ->
        goingUp = up
        stepCount++
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        latest(up)
    }
    Surface(
        Modifier.width(80.dp).height(176.dp)
            // Grows while the volume moves, so it shows around the finger.
            .graphicsLayer {
                scaleX = 1f + 0.14f * light
                scaleY = 1f + 0.06f * light
            }
            .draggable(
                rememberDraggableState { delta ->
                    val (steps, rest) = volumeSteps(travel + delta, STEP.value * view.resources.displayMetrics.density)
                    travel = rest
                    repeat(kotlin.math.abs(steps)) { press(steps > 0) }
                },
                Orientation.Vertical,
                enabled,
                onDragStopped = { travel = 0f },
            )
            .pointerInput(enabled) { if (enabled) detectTapGestures { press(it.y < size.height / 2) } }
            .semantics {
                contentDescription = "Volumen, desliza arriba o abajo"
                if (enabled) {
                    customActions = listOf(
                        CustomAccessibilityAction("Subir volumen") { press(true); true },
                        CustomAccessibilityAction("Bajar volumen") { press(false); true },
                    )
                }
            },
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = CircleShape,
        border = if (light > 0f) BorderStroke(3.dp, accent.copy(alpha = light)) else null,
    ) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(accent.copy(alpha = 0.2f + 0.2f * light), Offset(0f, size.height * (1 - fill)), Size(size.width, size.height * fill))
                if (light > 0f) {
                    // Strongest at the end the volume is heading to.
                    val colors = listOf(accent.copy(alpha = 0.55f * light), Color.Transparent)
                    drawRect(Brush.verticalGradient(if (goingUp) colors else colors.reversed()))
                }
            },
        ) {
            @Composable
            fun Chevron(up: Boolean, at: Alignment) {
                val lit = if (moving && goingUp == up) 1f else 0f
                val pull by animateFloatAsState(lit, label = "pull")
                Icon(
                    if (up) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    null,
                    Modifier.align(at).padding(vertical = 12.dp).size(32.dp).graphicsLayer {
                        translationY = (if (up) -6 else 6).dp.toPx() * pull
                        alpha = 0.55f + 0.45f * pull
                    },
                    ink,
                )
            }
            Chevron(up = true, Alignment.TopCenter)
            Chevron(up = false, Alignment.BottomCenter)
            // The level takes the place of the label while it moves, big enough to read past the thumb.
            val showNumber = moving && number != null
            Text(
                if (showNumber) "$number" else "VOL",
                Modifier.align(Alignment.Center),
                color = ink,
                style = if (showNumber) MaterialTheme.typography.displaySmall else MaterialTheme.typography.labelMedium,
                fontWeight = if (showNumber) FontWeight.Bold else null,
            )
        }
    }
}
