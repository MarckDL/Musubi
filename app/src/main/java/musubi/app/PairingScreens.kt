package musubi.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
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

/** Only for infrared: by Wi-Fi the TV reports its maker. [suggested] comes already marked. */
@Composable
fun ChooseBrand(suggested: IrBrand, pick: (IrBrand) -> Unit, cancel: () -> Unit) {
    Header("¿De qué marca es?", "Por infrarrojos el celular no puede saberlo. Puedes cambiarla después.")
    BrandPicker(suggested, pick, cancel)
}

/** Two large tiles with a drawn screen each; the brand name is the whole label. */
@Composable
fun BrandPicker(suggested: IrBrand, pick: (IrBrand) -> Unit, cancel: () -> Unit) {
    var brand by rememberSaveable { mutableStateOf(suggested) }
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IrBrand.entries.forEach { choice ->
            val on = brand == choice
            Column(
                Modifier.weight(1f).clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        if (on) 2.dp else 1.dp,
                        if (on) MaterialTheme.colorScheme.inversePrimary else MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.shapes.large,
                    )
                    .selectable(on, role = Role.RadioButton) { brand = choice }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TvArt(if (on) Glow.ON else Glow.OFF)
                Text(choice.title, style = MaterialTheme.typography.titleLarge)
                if (choice == IrBrand.LG) Text("Sin probar", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Button({ pick(brand) }, primaryAction) { Text("Usar ${brand.title}") }
    TextButton(cancel) { Text("Cancelar") }
}

@Composable
fun Devices(
    found: List<Found>,
    saved: Set<String>,
    host: String,
    typeHost: (String) -> Unit,
    pair: () -> Unit,
    choose: (Found) -> Unit,
) {
    Header("Musubi", "Enciende el televisor y conéctalo a la misma red Wi-Fi que este celular.")
    DeviceList(found, saved, host, typeHost, pair, choose)
}

/** What the search found and the box for typing an address. */
@Composable
fun DeviceList(
    found: List<Found>,
    saved: Set<String>,
    host: String,
    typeHost: (String) -> Unit,
    pair: () -> Unit,
    choose: (Found) -> Unit,
) {
    if (found.isEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text("Buscando televisores…")
        }
    }
    found.forEach { tv ->
        Surface(
            onClick = { choose(tv) },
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
                Column(Modifier.weight(1f)) {
                    Text(tv.name, style = MaterialTheme.typography.titleMedium)
                    val system = if (tv.kind == TvKind.WEBOS) "LG webOS" else "Google TV / Android TV"
                    Text(system, style = MaterialTheme.typography.bodySmall)
                }
                Text(if (tv.name in saved) "Guardado" else "Emparejar", style = MaterialTheme.typography.labelLarge)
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

/** webOS has no code to type: the TV asks on its own screen. */
@Composable
fun Prompt(cancel: () -> Unit) {
    Header("Acepta en el televisor", "La tele muestra un aviso: elige «Sí» con su control. Tienes un minuto.")
    CircularProgressIndicator()
    TextButton(cancel) { Text("Cancelar") }
}

@Composable
fun Connecting(cancel: () -> Unit) {
    Header("Conectando…", "Espera a que el televisor responda.")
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
