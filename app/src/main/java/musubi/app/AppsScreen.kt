package musubi.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import musubi.protocol.LinkState

/** [confirmed] is false for links nobody has seen working yet. [packageName] marks the app on screen. */
private class TvApp(val name: String, val link: String, val packageName: String, val confirmed: Boolean = true)

private val apps = listOf(
    TvApp("Netflix", "netflix://", "com.netflix.ninja"),
    TvApp("YouTube", "https://www.youtube.com", "com.google.android.youtube.tv"),
    TvApp("Prime Video", "https://app.primevideo.com", "com.amazon.amazonvideo.livingroom"),
    TvApp("Disney+", "https://www.disneyplus.com", "com.disney.disneyplus"),
    TvApp("Max", "https://play.max.com", "com.wbd.stream"),
    TvApp("Crunchyroll", "https://www.crunchyroll.com", "com.crunchyroll.crunchyroid", confirmed = false),
    TvApp("Spotify", "https://open.spotify.com", "com.spotify.tv.android", confirmed = false),
)

@Composable
fun AppsScreen(link: LinkState, launch: (String) -> Unit) {
    val connected = link as? LinkState.Connected
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        apps.forEach { app ->
            FilledTonalButton(
                { launch(app.link) },
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                enabled = connected != null,
            ) {
                val note = when {
                    connected?.currentApp == app.packageName -> " · en pantalla"
                    !app.confirmed -> " · sin confirmar"
                    else -> ""
                }
                Text(app.name + note)
            }
        }
        // The protocol reports neither installed apps nor launch errors.
        Text(
            "Si una app no se abre, puede que no esté instalada o que su enlace no funcione en este televisor.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
