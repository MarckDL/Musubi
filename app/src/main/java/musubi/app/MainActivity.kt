package musubi.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import musubi.protocol.Failure
import musubi.protocol.LinkState
import remote.Remotemessage.RemoteKeyCode

class MainActivity : ComponentActivity() {
    private val vm: RemoteViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        if (!needsNetworkPermission()) vm.resume()
    }

    override fun onStop() {
        super.onStop()
        // A rotation keeps the connection.
        if (!isChangingConfigurations) vm.pause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Screen() }
            }
        }
    }

    private fun needsNetworkPermission() = Build.VERSION.SDK_INT >= 37 &&
        checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED

    @Composable
    private fun Screen() {
        var allowed by rememberSaveable { mutableStateOf(!needsNetworkPermission()) }
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }

        // onStart already ran when the permission is granted from the dialog.
        LaunchedEffect(allowed) { if (allowed) vm.resume() }

        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Musubi", style = MaterialTheme.typography.headlineMedium)
            if (!allowed) {
                Text("Musubi necesita acceso a la red local para encontrar y controlar tu televisor.")
                Button({ ask.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }) { Text("Permitir") }
                return@Column
            }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            when {
                vm.step == Step.CONNECTING -> {
                    Text("Conectando…")
                    TextButton({ vm.cancel() }) { Text("Cancelar") }
                }
                vm.step == Step.WAITING_CODE -> Code(vm)
                vm.paired -> Remote(vm)
                else -> Devices(vm)
            }
        }
    }

    @Composable
    private fun Devices(vm: RemoteViewModel) {
        Text(if (vm.found.isEmpty()) "Buscando televisores…" else "Televisores encontrados")
        vm.found.forEach { (name, ip) ->
            Button({ vm.host = ip; vm.pair() }) { Text(name) }
        }
        OutlinedTextField(vm.host, { vm.host = it.trim() }, label = { Text("IP manual") }, singleLine = true)
        Button({ vm.pair() }, enabled = vm.host.isNotEmpty()) { Text("Emparejar") }
    }

    @Composable
    private fun Code(vm: RemoteViewModel) {
        var code by rememberSaveable { mutableStateOf("") }
        Text("Escribe el código que muestra el televisor")
        OutlinedTextField(code, { code = it.uppercase().take(6) }, label = { Text("Código") }, singleLine = true)
        Button({ vm.submitCode(code) }, enabled = code.length == 6) { Text("Emparejar") }
        TextButton({ vm.cancel() }) { Text("Cancelar") }
    }

    @Composable
    private fun Remote(vm: RemoteViewModel) {
        val link by vm.link.collectAsStateWithLifecycle()
        val connected = link is LinkState.Connected

        @Composable
        fun Key(label: String, key: RemoteKeyCode, description: String = label) = Button(
            { vm.send(key) },
            Modifier.widthIn(min = 88.dp).heightIn(min = 72.dp).semantics { contentDescription = description },
            enabled = connected,
        ) { Text(label) }

        Text(status(link), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Key("▲", RemoteKeyCode.KEYCODE_DPAD_UP, "Arriba")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Key("◀", RemoteKeyCode.KEYCODE_DPAD_LEFT, "Izquierda")
            Key("OK", RemoteKeyCode.KEYCODE_DPAD_CENTER)
            Key("▶", RemoteKeyCode.KEYCODE_DPAD_RIGHT, "Derecha")
        }
        Key("▼", RemoteKeyCode.KEYCODE_DPAD_DOWN, "Abajo")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Key("Atrás", RemoteKeyCode.KEYCODE_BACK)
            Key("Inicio", RemoteKeyCode.KEYCODE_HOME)
        }
        if (connected) {
            TextButton({ vm.disconnect() }) { Text("Desconectar") }
        } else {
            Button({ vm.reconnect() }) { Text("Reconectar ahora") }
        }
        TextButton({ vm.forget() }) { Text("Olvidar televisor") }
    }

    private fun status(link: LinkState) = when (link) {
        LinkState.Stopped -> "Desconectado"
        LinkState.Connecting -> "Conectando…"
        is LinkState.Connected -> if (link.isOn) "Conectado" else "Conectado · televisor en reposo"
        is LinkState.Waiting -> message(link.failure) + " Reintentando…"
        is LinkState.Failed -> message(link.failure)
    }

    private fun message(failure: Failure) = when (failure) {
        Failure.UNREACHABLE -> "No se encuentra el televisor. Revisa que esté encendido y en la misma red Wi-Fi."
        Failure.CONNECTION_LOST -> "Se perdió la conexión."
        Failure.NOT_PAIRED -> "El televisor ya no reconoce este celular. Olvídalo y vuelve a emparejar."
        Failure.WRONG_TV -> "En esa dirección hay otro dispositivo, no tu televisor emparejado."
        Failure.PROTOCOL -> "El televisor respondió algo inesperado."
    }
}
