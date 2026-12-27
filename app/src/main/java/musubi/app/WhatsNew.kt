package musubi.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat

/** What the app tells the first time it opens after updating, by versionCode. Every release needs an entry. */
val NEWS: Map<Int, List<String>> = mapOf(
    14 to listOf(
        "Teles LG: al tocar una app con la tele apagada, insiste hasta abrirla.",
        "Teles LG: los íconos de las apps se ven también con la tele apagada.",
    ),
    13 to listOf("Teles LG: la app insiste más al encenderlas y avisa si no puede."),
    12 to listOf(
        "Volumen deslizable, si lo prefieres a los botones: se elige en Ajustes.",
        "Teclado: en el modo YouTube hay un botón Buscar.",
    ),
    11 to listOf(
        "Tocar una app enciende la tele si está apagada o en reposo.",
        "En teles LG, las apps muestran sus íconos.",
    ),
    10 to listOf(
        "Ajustes, Apps, Control y los cuadros emergentes estrenan diseño.",
        "Lo que escribes aparece en la tele al momento; para YouTube, elige YouTube y busca desde el teclado.",
        "El touchpad tiene botones Atrás e Inicio.",
    ),
    9 to listOf("Televisores LG (webOS) por Wi-Fi, todavía sin probar en uno."),
    8 to listOf("Guarda varios televisores y cambia entre ellos tocando el nombre de arriba."),
    7 to listOf(
        "Infrarrojos también para televisores LG (se elige la marca).",
        "En una instalación nueva se busca el televisor directamente, sin preguntar antes cómo conectarte.",
    ),
    3 to listOf("Al actualizar, un aviso te cuenta qué hay de nuevo en Musubi."),
    6 to listOf("Los botones responden antes y ya no se quedan repitiendo."),
    5 to listOf(
        "Habla con el televisor desde el botón de micrófono (por Wi-Fi).",
        "Teclado numérico para ir a un canal por su número.",
        "Los botones CH cambian de canal en la TV.",
        "Paramount+ en la lista de apps.",
        "Abrir una app que no responde ya no corta la conexión.",
    ),
    4 to listOf(
        "Al abrirse, Musubi avisa si hay una versión nueva.",
        "Ajustes estrena diseño: las apps se reordenan arrastrando.",
        "Puedes controlar el televisor por infrarrojos, sin Wi-Fi, si tu celular lo permite.",
        "En una instalación nueva, esos celulares eligen al inicio entre Wi-Fi e infrarrojos.",
    ),
)

/**
 * Null when there is nothing to tell. [seen] is the last version already told, 0 when none was recorded:
 * then only an [updated] install, not a new one, hears about the current version. Skipped versions add up.
 */
fun pendingNews(seen: Int, code: Int, updated: Boolean, all: Map<Int, List<String>> = NEWS): List<String>? {
    if (seen >= code || (seen == 0 && !updated)) return null
    val from = if (seen == 0) code else seen + 1
    return (from..code).flatMap { all[it].orEmpty() }.ifEmpty { null }
}

private const val SEEN = "seenVersion"

@Composable
fun WhatsNew() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", 0) }
    val info = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    val code = remember { PackageInfoCompat.getLongVersionCode(info).toInt() }
    var items by remember {
        val pending = pendingNews(prefs.getInt(SEEN, 0), code, info.lastUpdateTime > info.firstInstallTime)
        if (pending == null) prefs.edit().putInt(SEEN, code).apply()
        mutableStateOf(pending)
    }
    val news = items ?: return
    // Only closing it counts as read.
    val close = {
        prefs.edit().putInt(SEEN, code).apply()
        items = null
    }
    AlertDialog(
        onDismissRequest = close,
        icon = { Image(painterResource(R.drawable.ic_knot), null, Modifier.size(72.dp)) },
        title = { Text("Novedades de Musubi ${info.versionName}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                news.forEach {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•")
                        Text(it)
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Entendido") } },
    )
}
