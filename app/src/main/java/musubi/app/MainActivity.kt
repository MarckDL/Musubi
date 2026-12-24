package musubi.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import remote.Remotemessage.RemoteKeyCode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Screen(viewModel()) }
            }
        }
    }

    private fun needsNetworkPermission() = Build.VERSION.SDK_INT >= 37 &&
        checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED

    @Composable
    private fun Screen(vm: RemoteViewModel) {
        var allowed by rememberSaveable { mutableStateOf(!needsNetworkPermission()) }
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }

        LaunchedEffect(allowed) {
            if (!allowed) return@LaunchedEffect
            vm.discover()
            if (vm.paired && vm.state == State.DISCONNECTED) vm.connect()
        }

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
            when (vm.state) {
                State.DISCONNECTED -> Devices(vm)
                State.CONNECTING -> Text("Conectando…")
                State.WAITING_CODE -> Code(vm)
                State.CONNECTED -> Remote(vm)
            }
        }
    }

    @Composable
    private fun Devices(vm: RemoteViewModel) {
        Text(if (vm.found.isEmpty()) "Buscando televisores…" else "Televisores encontrados")
        vm.found.forEach { (name, ip) ->
            Button({ vm.host = ip; vm.connect() }) { Text(name) }
        }
        OutlinedTextField(vm.host, { vm.host = it.trim() }, label = { Text("IP manual") }, singleLine = true)
        Button({ vm.connect() }, enabled = vm.host.isNotEmpty()) { Text("Conectar") }
        if (vm.paired) TextButton({ vm.forget() }) { Text("Olvidar televisor") }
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
        @Composable
        fun Key(label: String, key: RemoteKeyCode, description: String = label) = Button(
            { vm.send(key) },
            Modifier.widthIn(min = 88.dp).heightIn(min = 72.dp).semantics { contentDescription = description },
        ) { Text(label) }

        Text("Conectado")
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
        TextButton({ vm.cancel() }) { Text("Desconectar") }
    }
}
