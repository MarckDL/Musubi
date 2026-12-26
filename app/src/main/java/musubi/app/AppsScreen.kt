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
    /** Infrared command of the app's button on each brand's remote; without one it cannot be opened that way. */
    val infrared: Map<IrBrand, Int> = emptyMap(),
)

internal val tvApps = listOf(
    TvApp("Netflix", "netflix://", "com.netflix.ninja", Color.Black, R.drawable.logo_netflix, Color(0xFFE50914), infrared = mapOf(IrBrand.HISENSE to 0x2D, IrBrand.LG to 0x56)),
    TvApp("YouTube", "https://www.youtube.com", "com.google.android.youtube.tv", Color.White, R.drawable.logo_youtube, Color(0xFFFF0000), infrared = mapOf(IrBrand.HISENSE to 0xAA)),
    TvApp("Prime Video", "https://app.primevideo.com", "com.amazon.amazonvideo.livingroom", Color(0xFF00648F), R.drawable.logo_primevideo, logoSize = 88, infrared = mapOf(IrBrand.HISENSE to 0xBB, IrBrand.LG to 0x5C)),
    TvApp("Disney+", "https://www.disneyplus.com", "com.disney.disneyplus", Color(0xFF113CCF), R.drawable.logo_disney, logoSize = 84, infrared = mapOf(IrBrand.HISENSE to 0x6A)),
    TvApp("Max", "https://play.max.com", "com.wbd.stream", Color.Black, R.drawable.logo_hbomax),
    TvApp("Crunchyroll", "crunchyroll://", "com.crunchyroll.crunchyroid", Color(0xFFF47521), R.drawable.logo_crunchyroll),
    // The international app (com.cbs.ca) takes its own scheme and needs a path; the US one differs.
    TvApp("Paramount+", "pplusintl://www.paramountplus.com/browse", "com.cbs.ca", Color(0xFF0064FF), R.drawable.logo_paramount),
    TvApp("Spotify", "https://open.spotify.com", "com.spotify.tv.android", Color(0xFF121212), R.drawable.logo_spotify, Color(0xFF1ED760), confirmed = false),
)

private const val COLUMNS = 3

@Composable
fun AppsScreen(
    link: LinkState,
    visible: List<String>,
    launch: (String) -> Unit,
    /** Given when controlling by infrared, with the [brand] being imitated. */
    sendInfrared: ((Int) -> Unit)? = null,
    brand: IrBrand = IrBrand.HISENSE,
) {
    val connected = link as? LinkState.Connected
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (visible.isEmpty()) Text("Ocultaste todas las apps. Actívalas en Ajustes.")
        val apps = visible.mapNotNull { name -> tvApps.find { it.name == name } }
            .filter { sendInfrared == null || brand in it.infrared }
        apps.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { app ->
                    val onScreen = connected?.currentApp == app.packageName
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Tile(app, onScreen, sendInfrared != null || connected != null) {
                            if (sendInfrared != null) sendInfrared(app.infrared.getValue(brand)) else launch(app.link)
                        }
                        val note = when {
                            onScreen -> "En pantalla"
                            sendInfrared == null && !app.confirmed -> "Sin confirmar"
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
            if (sendInfrared != null) {
                "Por infrarrojos solo se abren las apps que tienen botón en el control. Las demás: Inicio y flechas."
            } else {
                "Si una app no se abre, puede que no esté instalada o que su enlace no funcione en este televisor."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The apps an LG TV says it has; the known ones keep their logo. */
@Composable
fun TvApps(link: LinkState, launch: (String) -> Unit) {
    val connected = link as? LinkState.Connected
    val neutral = MaterialTheme.colorScheme.secondaryContainer
    val ink = MaterialTheme.colorScheme.onSecondaryContainer
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (connected?.apps.isNullOrEmpty()) Text("El televisor todavía no envió su lista de apps.")
        connected?.apps.orEmpty().chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { entry ->
                    val known = tvApps.find { it.name.equals(entry.title, ignoreCase = true) && it.logo != null }
                    val app = known ?: TvApp(entry.title, entry.id, entry.id, neutral, tint = ink)
                    val onScreen = connected?.currentApp == entry.id
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Tile(app, onScreen, enabled = true) { launch(entry.id) }
                        Text(entry.title, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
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
                app.name.take(10),
                Modifier.clearAndSetSemantics {},
                color = app.tint,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
