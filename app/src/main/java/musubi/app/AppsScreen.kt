package musubi.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import musubi.protocol.LinkState

/**
 * [confirmed] is false for links nobody has seen working yet. [packageName] marks the app on screen.
 * [logo] is drawn in [tint] on [brand]; without one the name is the logo.
 */
internal class TvApp(
    val name: String,
    val link: String,
    val packageName: String,
    val brand: Color,
    val logo: Int? = null,
    val tint: Color = Color.White,
    val confirmed: Boolean = true,
    /** Wordmarks need more room than symbols. */
    val logoSize: Int = 52,
)

internal val tvApps = listOf(
    TvApp("Netflix", "netflix://", "com.netflix.ninja", Color.Black, R.drawable.logo_netflix, Color(0xFFE50914)),
    TvApp("YouTube", "https://www.youtube.com", "com.google.android.youtube.tv", Color.White, R.drawable.logo_youtube, Color(0xFFFF0000)),
    TvApp("Prime Video", "https://app.primevideo.com", "com.amazon.amazonvideo.livingroom", Color(0xFF00648F), R.drawable.logo_primevideo, logoSize = 88),
    TvApp("Disney+", "https://www.disneyplus.com", "com.disney.disneyplus", Color(0xFF113CCF), R.drawable.logo_disney, logoSize = 84),
    TvApp("Max", "https://play.max.com", "com.wbd.stream", Color.Black, R.drawable.logo_hbomax),
    TvApp("Crunchyroll", "crunchyroll://", "com.crunchyroll.crunchyroid", Color(0xFFF47521), R.drawable.logo_crunchyroll),
    TvApp("Spotify", "https://open.spotify.com", "com.spotify.tv.android", Color(0xFF121212), R.drawable.logo_spotify, Color(0xFF1ED760), confirmed = false),
)

private const val COLUMNS = 3

@Composable
fun AppsScreen(link: LinkState, visible: List<String>, launch: (String) -> Unit) {
    val connected = link as? LinkState.Connected
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (visible.isEmpty()) Text("Ocultaste todas las apps. Actívalas en Ajustes.")
        visible.mapNotNull { name -> tvApps.find { it.name == name } }.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { app ->
                    val onScreen = connected?.currentApp == app.packageName
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Tile(app, onScreen, connected != null) { launch(app.link) }
                        val note = when {
                            onScreen -> "En pantalla"
                            !app.confirmed -> "Sin confirmar"
                            else -> null
                        }
                        Text(app.name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                        if (note != null) {
                            val tone = if (onScreen) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            Text(note, style = MaterialTheme.typography.labelSmall, color = tone)
                        }
                    }
                }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        // The protocol reports neither installed apps nor launch errors.
        Text(
            "Si una app no se abre, puede que no esté instalada o que su enlace no funcione en este televisor.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Tile(app: TvApp, onScreen: Boolean, enabled: Boolean, open: () -> Unit) = Surface(
    onClick = open,
    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
    enabled = enabled,
    shape = MaterialTheme.shapes.large,
    color = if (enabled) app.brand else app.brand.copy(alpha = 0.4f),
    border = BorderStroke(
        if (onScreen) 3.dp else 1.dp,
        if (onScreen) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
    ),
) {
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        if (app.logo != null) {
            Icon(painterResource(app.logo), "Abrir ${app.name}", Modifier.size(app.logoSize.dp), app.tint)
        } else {
            // The name under the tile already reads it out.
            Text(
                app.name,
                Modifier.clearAndSetSemantics {},
                color = app.tint,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
