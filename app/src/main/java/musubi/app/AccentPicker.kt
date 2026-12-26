package musubi.app

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val hues = listOf("Ámbar" to 36f, "Coral" to 12f, "Rosa" to 340f, "Lavanda" to 265f, "Cielo" to 208f, "Menta" to 155f)

/** The family [accent] was picked from; null for one taken from a picture. */
fun styleOf(accent: Int): AccentStyle? = AccentStyle.entries.firstOrNull {
    val other = it.color(hueOf(accent))
    // Rounding through HSL moves a channel by a unit or two.
    listOf(16, 8, 0).all { shift -> abs((other shr shift and 0xFF) - (accent shr shift and 0xFF)) <= 3 }
}

/** The swatch name closest to the hue of [accent]. */
fun hueName(accent: Int): String {
    val hue = hueOf(accent)
    return hues.minBy { (_, other) -> val d = abs(hue - other); minOf(d, 360 - d) }.first
}

private const val SAMPLE_PX = 128

/** Reads a small copy of the picture: enough to find its colors. */
private fun colorsOf(open: () -> java.io.InputStream?): List<Int> {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open()?.use { BitmapFactory.decodeStream(it, null, size) }
    var sample = 1
    while (maxOf(size.outWidth, size.outHeight) / sample > SAMPLE_PX) sample *= 2
    val bitmap = open()?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("unreadable picture")
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return dominantColors(pixels)
}

@Composable
fun AccentPicker(accent: Int, choose: (Int) -> Unit) {
    var style by rememberSaveable { mutableStateOf(styleOf(accent) ?: AccentStyle.VIVID) }
    var fromPicture by rememberSaveable { mutableStateOf(listOf<Int>()) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    // The system photo picker hands over one picture; no storage permission.
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val found = runCatching { withContext(Dispatchers.IO) { colorsOf { resolver.openInputStream(uri) } } }
            fromPicture = found.getOrDefault(emptyList())
            problem = when {
                found.isFailure -> "No se pudo leer la imagen. Prueba con otra."
                fromPicture.isEmpty() -> "Esa imagen no tiene colores marcados. Prueba con otra."
                else -> null
            }
            fromPicture.firstOrNull()?.let(choose)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            AccentStyle.entries.forEachIndexed { index, entry ->
                SegmentedButton(
                    selected = style == entry,
                    onClick = {
                        style = entry
                        choose(entry.color(hueOf(accent)))
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, AccentStyle.entries.size),
                ) { Text(entry.title) }
            }
        }
        Swatches(hues.map { (name, hue) -> name to style.color(hue) }, accent, choose)

        val name = "Tono del color"
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxWidth().height(16.dp).clip(CircleShape)
                    .background(Brush.horizontalGradient((0..360 step 30).map { Color(style.color(it.toFloat())) })),
            )
            Slider(
                value = hueOf(accent),
                onValueChange = { choose(style.color(it.coerceAtMost(359f))) },
                modifier = Modifier.semantics { contentDescription = name },
                valueRange = 0f..359f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.onSurface,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                ),
            )
        }

        OutlinedButton(
            { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.Image, null)
            Text("  Sacar colores de una imagen")
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (fromPicture.isNotEmpty()) {
            Text("De tu imagen", style = MaterialTheme.typography.labelLarge)
            Swatches(fromPicture.mapIndexed { i, color -> "Color ${i + 1} de la imagen" to color }, accent, choose)
        }
    }
}

@Composable
private fun Swatches(colors: List<Pair<String, Int>>, selected: Int, choose: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
) {
    colors.forEach { (name, argb) ->
        val color = Color(argb)
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(color)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .selectable(argb == selected, role = Role.RadioButton) { choose(argb) }
                .semantics { contentDescription = name },
            contentAlignment = Alignment.Center,
        ) {
            if (argb == selected) {
                Icon(Icons.Rounded.Check, null, tint = if (color.luminance() > 0.35f) Color.Black else Color.White)
            }
        }
    }
    // A picture may give fewer colors: keep them the same size and spacing.
    repeat(hues.size - colors.size) { Box(Modifier.size(48.dp)) }
}
