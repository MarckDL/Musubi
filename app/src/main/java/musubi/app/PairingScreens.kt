package musubi.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val primaryAction = Modifier.fillMaxWidth().heightIn(min = 56.dp)

/** Knot, title and one sentence saying what to do now. */
@Composable
private fun Header(title: String, hint: String) {
    Image(painterResource(R.drawable.ic_knot), null, Modifier.size(144.dp))
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(
        hint,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
fun Permission(allow: () -> Unit) {
    Header("Musubi", "Para encontrar y controlar tu televisor necesita acceso a la red local.")
    Button(allow, primaryAction) { Text("Permitir") }
}

@Composable
fun ChooseConnection(wifi: () -> Unit, infrared: () -> Unit) {
    Header("Musubi", "¿Cómo quieres controlar el televisor? Puedes cambiarlo después en Ajustes.")
    Choice(
        Icons.Rounded.Wifi,
        "Por Wi-Fi",
        "Para Android TV. Con teclado y nivel de volumen. Se empareja una vez.",
        wifi,
    )
    Choice(
        Icons.Rounded.SettingsRemote,
        "Por infrarrojos",
        "Apuntando al televisor Hisense, sin Wi-Fi ni emparejar.",
        infrared,
    )
}

@Composable
private fun Choice(icon: ImageVector, title: String, detail: String, pick: () -> Unit) = Surface(
    onClick = pick,
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer,
) {
    Row(
        Modifier.heightIn(min = 96.dp).padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(32.dp), MaterialTheme.colorScheme.tertiary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Devices(found: Map<String, String>, host: String, typeHost: (String) -> Unit, pair: () -> Unit) {
    Header("Musubi", "Enciende el televisor y conéctalo a la misma red Wi-Fi que este celular.")
    if (found.isEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text("Buscando televisores…")
        }
    }
    found.forEach { (name, ip) ->
        Surface(
            onClick = {
                typeHost(ip)
                pair()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Row(
                Modifier.heightIn(min = 72.dp).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Tv, null, Modifier.size(32.dp), MaterialTheme.colorScheme.tertiary)
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("Emparejar", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    Text("¿No aparece? Escribe su dirección IP.", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(
        host,
        { typeHost(it.trim()) },
        Modifier.fillMaxWidth(),
        label = { Text("IP del televisor") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { if (host.isNotEmpty()) pair() }),
    )
    Button(pair, primaryAction, enabled = host.isNotEmpty()) { Text("Emparejar por IP") }
}

@Composable
fun Connecting(cancel: () -> Unit) {
    Header("Conectando…", "Espera a que el televisor muestre el código.")
    CircularProgressIndicator()
    TextButton(cancel) { Text("Cancelar") }
}

@Composable
fun Code(submit: (String) -> Unit, cancel: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    Header("Escribe el código", "Son los 6 caracteres que muestra el televisor.")
    OutlinedTextField(
        code,
        { code = it.uppercase().take(6) },
        Modifier.fillMaxWidth(),
        label = { Text("Código") },
        textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center, letterSpacing = 8.sp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (code.length == 6) submit(code) }),
    )
    Button({ submit(code) }, primaryAction, enabled = code.length == 6) { Text("Emparejar") }
    TextButton(cancel) { Text("Cancelar") }
}
