package musubi.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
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
 * [packageName] marks the app on screen.
 * [logo] is drawn in [tint] on [brand]; without one the name is the logo.
 */
internal class TvApp(
    val name: String,
    val link: String,
    val packageName: String,
    val brand: Color,
    val logo: Int? = null,
    val tint: Color = Color.White,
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
    TvApp("Spotify", "https://open.spotify.com", "com.spotify.tv.android", Color(0xFF121212), R.drawable.logo_spotify, Color(0xFF1ED760)),
)

private const val COLUMNS = 3

private const val NOTICE_MS = 3_500L

@Composable
fun AppsScreen(
    link: LinkState,
    settings: Settings,
    launch: (String) -> Unit,
    /** Given when controlling by infrared, with the [brand] being imitated. */
    sendInfrared: ((Int) -> Unit)? = null,
    brand: IrBrand = IrBrand.HISENSE,
) {
    val connected = link as? LinkState.Connected
    var editing by rememberSaveable { mutableStateOf(false) }
    val (notice, notify) = rememberNotice()
    val visible = settings.appOrder - settings.hiddenApps
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (visible.isEmpty()) Text("Ocultaste todas las apps.")
        val apps = visible.mapNotNull { name -> tvApps.find { it.name == name } }
            .filter { sendInfrared == null || brand in it.infrared }
        apps.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { app ->
                    val onScreen = connected?.currentApp == app.packageName
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Tile(app, onScreen, sendInfrared != null || connected != null) {
                            if (sendInfrared != null) {
                                sendInfrared(app.infrared.getValue(brand))
                                notify("Orden de ${app.name} enviada. Apunta el celular a la tele.")
                            } else {
                                launch(app.link)
                                // Neither installed apps nor launch errors are reported by the protocol.
                                notify("Abriendo ${app.name}… Si no aparece, puede que no esté instalada.")
                            }
                        }
                        Text(app.name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                        if (onScreen) {
                            Text("En pantalla", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Notice(notice)
        if (sendInfrared != null) {
            Text(
                "Por infrarrojos solo se abren las apps que tienen botón en el control.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton({ editing = true }, Modifier.align(Alignment.CenterHorizontally)) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
            Text("Ordenar u ocultar", Modifier.padding(start = 8.dp))
        }
    }
    if (editing) {
        FloatingPanel("Tus apps", { editing = false }) {
            AppList(settings.appOrder, settings.hiddenApps, settings::showApp, settings::moveApp)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                TextButton(settings::resetApps) { Text("Restablecer") }
                TextButton({ editing = false }) { Text("Listo") }
            }
        }
    }
}

/** A short message that goes away by itself, and how to show one. */
@Composable
private fun rememberNotice(): Pair<String?, (String) -> Unit> {
    var notice by remember { mutableStateOf<String?>(null) }
    // Counts the taps, so the same message starts its time again.
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(shown) {
        delay(NOTICE_MS)
        notice = null
    }
    return notice to {
        notice = it
        shown++
    }
}

@Composable
private fun Notice(text: String?) = AnimatedVisibility(text != null) {
    // The last message stays while the box fades out.
    var last by remember { mutableStateOf("") }
    if (text != null) last = text
    Surface(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) { Text(last, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium) }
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
                        Text(
                            entry.title,
                            Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Tile(app: TvApp, onScreen: Boolean, enabled: Boolean, open: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, label = "press")
    Surface(
    onClick = open,
    interactionSource = touch,
    modifier = Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (enabled) 1f else 0.4f
    },
    enabled = enabled,
    shape = MaterialTheme.shapes.large,
    color = app.brand,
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
                app.name.take(12),
                Modifier.clearAndSetSemantics {},
                color = app.tint,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
}
