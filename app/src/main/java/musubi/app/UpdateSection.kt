package musubi.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Searching on demand; unlike the dialog at launch, it reports every outcome. */
@Composable
fun UpdateSection() {
    val context = LocalContext.current
    val current = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<Release?>(null) }

    fun work(doing: String, failed: String, action: suspend () -> Unit) {
        busy = true
        message = doing
        scope.launch {
            runCatching { action() }.onFailure { message = failed }
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Versión instalada: $current")
        message?.let {
            Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
        }
        val release = found
        if (release == null) {
            OutlinedButton(
                {
                    work("Buscando…", "No se pudo buscar. Revisa tu conexión a internet.") {
                        val latest = withContext(Dispatchers.IO) { latestRelease() }
                        found = latest?.takeIf { isNewer(it.version, current) }
                        message = when {
                            latest == null -> "Todavía no hay versiones publicadas."
                            found == null -> "Ya tienes la última versión."
                            else -> "Hay una versión nueva: ${latest.version}"
                        }
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = !busy,
            ) { Text("Buscar actualizaciones") }
        } else {
            if (release.notes.isNotEmpty()) {
                Text("Novedades", style = MaterialTheme.typography.titleSmall)
                Text(release.notes, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                {
                    work("Descargando…", "No se pudo descargar. Inténtalo de nuevo.") {
                        downloadAndInstall(context, release)
                        message = "Confirma la instalación en la ventana de Android."
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = !busy,
            ) { Text("Descargar e instalar ${release.version}") }
        }
    }
}

/** Shown at launch when there is a newer version. [close] says whether to stop offering this one. */
@Composable
fun UpdateDialog(release: Release, close: (putOff: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // Once an update was attempted, closing is not the same as leaving it for later.
    val later = { if (!busy) close(message == null) }
    AlertDialog(
        onDismissRequest = later,
        title = { Text("Musubi ${release.version} disponible") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (release.notes.isNotEmpty()) Text(release.notes)
                message?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            }
        },
        confirmButton = {
            TextButton(
                {
                    busy = true
                    message = "Descargando…"
                    scope.launch {
                        runCatching { downloadAndInstall(context, release) }
                            .onSuccess { message = "Confirma la instalación en la ventana de Android." }
                            .onFailure { message = "No se pudo descargar. Inténtalo de nuevo." }
                        busy = false
                    }
                },
                enabled = !busy,
            ) { Text("Actualizar") }
        },
        dismissButton = { TextButton(later, enabled = !busy) { Text(if (message == null) "Después" else "Cerrar") } },
    )
}
