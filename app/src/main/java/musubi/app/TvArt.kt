package musubi.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** How alive a TV looks: lit, waiting for an answer, or dark. */
enum class Glow { ON, PENDING, OFF }

/** A screen on its stand, drawn so it follows the accent; the halo behind it is the state. */
@Composable
fun TvArt(glow: Glow, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primaryContainer
    val frame = MaterialTheme.colorScheme.outline
    val off = MaterialTheme.colorScheme.surfaceContainerHighest
    val screen by animateColorAsState(if (glow == Glow.OFF) off else lerp(off, accent, 0.55f), label = "screen")
    val halo by animateColorAsState(if (glow == Glow.OFF) accent.copy(alpha = 0f) else accent.copy(alpha = 0.45f), label = "halo")
    // Only a pending TV breathes; the system's "remove animations" stills it.
    val breath = if (glow == Glow.PENDING) {
        val pulse by rememberInfiniteTransition(label = "pending")
            .animateFloat(0.3f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
        pulse
    } else {
        1f
    }
    Canvas(modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
        val width = size.width * 0.74f
        val height = width * 9 / 16
        val at = Offset((size.width - width) / 2, size.height * 0.12f)
        val center = at + Offset(width / 2, height / 2)
        drawCircle(
            Brush.radialGradient(listOf(halo.copy(alpha = halo.alpha * breath), Color.Transparent), center, width * 0.68f),
            width * 0.68f,
            center,
        )
        val corner = CornerRadius(6.dp.toPx())
        drawRoundRect(frame, at, Size(width, height), corner)
        val bezel = 2.dp.toPx()
        drawRoundRect(
            Brush.linearGradient(listOf(screen, lerp(screen, off, 0.6f)), at, at + Offset(width, height)),
            at + Offset(bezel, bezel),
            Size(width - 2 * bezel, height - 2 * bezel),
            corner,
        )
        val neck = Size(width * 0.06f, height * 0.14f)
        drawRect(frame, Offset(center.x - neck.width / 2, at.y + height), neck)
        val foot = Size(width * 0.34f, 3.dp.toPx())
        drawRoundRect(frame, Offset(center.x - foot.width / 2, at.y + height + neck.height), foot, CornerRadius(foot.height))
    }
}
