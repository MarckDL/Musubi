package musubi.app

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

/** The family of swatches and of the hue bar: how saturated and how light. */
enum class AccentStyle(val title: String, private val saturation: Float, private val lightness: Float) {
    PASTEL("Pastel", 0.72f, 0.80f),
    VIVID("Vivo", 1f, 0.60f),
    SOFT("Suave", 0.34f, 0.66f),
    ;

    fun color(hue: Float): Int = Color.hsl(hue.mod(360f), saturation, lightness).toArgb()
}

val DEFAULT_ACCENT = AccentStyle.VIVID.color(36f)

private class Hsl(val h: Float, val s: Float, val l: Float)

private fun hsl(argb: Int): Hsl {
    val r = (argb shr 16 and 0xFF) / 255f
    val g = (argb shr 8 and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    val l = (max + min) / 2
    if (d == 0f) return Hsl(0f, 0f, l)
    val h = when (max) {
        r -> ((g - b) / d).mod(6f)
        g -> (b - r) / d + 2
        else -> (r - g) / d + 4
    }
    return Hsl(h * 60, d / (1 - abs(2 * l - 1)), l)
}

fun hueOf(argb: Int): Float = hsl(argb).h

private fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

/**
 * Surfaces are neutrals with a trace of the accent's hue. The accent itself fills OK, switches and
 * checks (primaryContainer). Text in the light theme stays near black: an accent darkened until it
 * is readable on white turns muddy.
 */
fun schemeFor(accent: Int, dark: Boolean): ColorScheme {
    val seed = hsl(accent)
    val h = seed.h
    // A gray accent must not tint the surfaces red (hue 0).
    val tint = minOf(seed.s, 1f)
    fun tone(saturation: Float, lightness: Float) = Color.hsl(h, saturation * tint, lightness)

    val fill = Color.hsl(h, seed.s.coerceIn(0f, 1f), seed.l.coerceIn(0.45f, 0.85f))
    val onFill = listOf(tone(0.9f, 0.09f), Color.White).firstOrNull { contrast(it, fill) >= 4.5f } ?: Color.Black

    /** The fill itself, darkened or lightened until its outline reads against [ground]. */
    fun edge(ground: Color, step: Float): Color {
        var light = seed.l.coerceIn(0.45f, 0.85f)
        var color = fill
        while (contrast(color, ground) < 3f && light + step in 0f..1f) {
            light += step
            color = Color.hsl(h, seed.s.coerceIn(0f, 1f), light)
        }
        return color
    }

    return if (dark) {
        val high = tone(0.10f, 0.145f)
        // The accent as text: lightened until it reads on the lightest surface it sits on.
        var ink = fill
        var light = seed.l.coerceIn(0.45f, 0.85f)
        while (contrast(ink, high) < 4.5f && light < 0.98f) {
            light += 0.02f
            ink = Color.hsl(h, seed.s.coerceIn(0f, 1f), light.coerceAtMost(1f))
        }
        val text = tone(0.18f, 0.93f)
        darkColorScheme(
            background = tone(0.08f, 0.065f),
            surface = tone(0.08f, 0.065f),
            surfaceContainerLow = tone(0.08f, 0.085f),
            surfaceContainer = tone(0.09f, 0.105f),
            surfaceContainerHigh = high,
            surfaceContainerHighest = tone(0.11f, 0.175f),
            secondaryContainer = tone(0.11f, 0.15f),
            onSecondaryContainer = text,
            primary = ink,
            inversePrimary = edge(tone(0.11f, 0.15f), 0.02f),
            onPrimary = tone(0.9f, 0.08f),
            secondary = ink,
            onSecondary = tone(0.9f, 0.08f),
            primaryContainer = fill,
            onPrimaryContainer = onFill,
            tertiary = ink,
            onTertiary = tone(0.9f, 0.08f),
            tertiaryContainer = tone(0.55f, 0.20f),
            onTertiaryContainer = tone(0.9f, 0.86f),
            onSurface = text,
            onSurfaceVariant = tone(0.10f, 0.76f),
            outline = tone(0.07f, 0.55f),
            outlineVariant = tone(0.09f, 0.27f),
        )
    } else {
        val text = tone(0.14f, 0.11f)
        lightColorScheme(
            background = Color.White,
            surface = Color.White,
            surfaceContainerLow = tone(0.30f, 0.978f),
            surfaceContainer = tone(0.28f, 0.966f),
            surfaceContainerHigh = tone(0.26f, 0.950f),
            surfaceContainerHighest = tone(0.24f, 0.930f),
            secondaryContainer = tone(0.30f, 0.952f),
            onSecondaryContainer = text,
            primary = text,
            inversePrimary = edge(tone(0.30f, 0.952f), -0.02f),
            onPrimary = Color.White,
            secondary = text,
            onSecondary = Color.White,
            primaryContainer = fill,
            onPrimaryContainer = onFill,
            tertiary = text,
            onTertiary = Color.White,
            tertiaryContainer = tone(0.85f, 0.91f),
            onTertiaryContainer = tone(0.9f, 0.14f),
            onSurface = text,
            onSurfaceVariant = tone(0.08f, 0.32f),
            outline = tone(0.06f, 0.48f),
            outlineVariant = tone(0.12f, 0.85f),
        )
    }
}

/** The strongest colors of a picture, most present first; grays, near black and near white do not count. */
fun dominantColors(pixels: IntArray, max: Int = 5): List<Int> {
    class Bin(var weight: Float = 0f, var r: Float = 0f, var g: Float = 0f, var b: Float = 0f)
    val bins = Array(24) { Bin() }
    for (pixel in pixels) {
        val c = hsl(pixel)
        val weight = c.s * (1 - abs(2 * c.l - 1))
        if (weight < 0.2f) continue
        bins[(c.h / 15).toInt().coerceIn(0, 23)].apply {
            this.weight += weight
            r += weight * (pixel shr 16 and 0xFF)
            g += weight * (pixel shr 8 and 0xFF)
            b += weight * (pixel and 0xFF)
        }
    }
    val chosen = mutableListOf<Int>()
    for (i in bins.indices.sortedByDescending { bins[it].weight }) {
        if (bins[i].weight == 0f || chosen.size == max) break
        // Neighbouring bins are the same color to the eye.
        if (chosen.any { val d = abs(i - it); minOf(d, 24 - d) <= 1 }) continue
        chosen += i
    }
    return chosen.map {
        val bin = bins[it]
        0xFF000000.toInt() or ((bin.r / bin.weight + 0.5f).toInt() shl 16) or
            ((bin.g / bin.weight + 0.5f).toInt() shl 8) or (bin.b / bin.weight + 0.5f).toInt()
    }
}
