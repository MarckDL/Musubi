package musubi.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Shown while the microphone streams to the TV: a mic with a ring that breathes. */
@Composable
fun Listening(finish: () -> Unit) = FloatingPanel("Escuchando…", finish) {
    val wave by rememberInfiniteTransition(label = "voice")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1_200), RepeatMode.Restart), label = "wave")
    Box(Modifier.size(160.dp), Alignment.Center) {
        Box(
            Modifier.size(96.dp).graphicsLayer {
                scaleX = 1f + wave * 0.6f
                scaleY = scaleX
                alpha = 1f - wave
            }.background(MaterialTheme.colorScheme.primary, CircleShape),
        )
        Box(Modifier.size(96.dp).background(MaterialTheme.colorScheme.primary, CircleShape), Alignment.Center) {
            Icon(Icons.Rounded.Mic, null, Modifier.size(44.dp), MaterialTheme.colorScheme.onPrimary)
        }
    }
    Text(
        "Habla ahora; se cierra sola cuando terminas. Tu voz va al televisor y no se guarda.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Button(finish, Modifier.fillMaxWidth().height(52.dp)) { Text("Listo") }
}
