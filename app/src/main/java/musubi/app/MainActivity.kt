package musubi.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.remember
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import musubi.protocol.Failure
import musubi.protocol.LinkState
import remote.Remotemessage.RemoteDirection

private enum class Tab(val title: String, val icon: ImageVector) {
    CONTROL("Control", Icons.Rounded.SettingsRemote),
    APPS("Apps", Icons.Rounded.GridView),
    TOUCHPAD("Touchpad", Icons.Rounded.TouchApp),
    SETTINGS("Ajustes", Icons.Rounded.Settings),
}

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
            val dark = when (vm.settings.theme) {
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            // Status and navigation bar icons follow the theme of the app, not the phone's.
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                enableEdgeToEdge(bars, bars)
            }
            MaterialTheme(colorScheme = if (dark) MusubiDark else MusubiLight, typography = MusubiType) {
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

        var tab by rememberSaveable { mutableStateOf(Tab.CONTROL) }
        val showTabs = allowed && vm.paired && vm.step == Step.IDLE

        Scaffold(
            bottomBar = {
                if (showTabs) NavigationBar {
                    Tab.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { Icon(it.icon, contentDescription = null) },
                            label = { Text(it.title) },
                        )
                    }
                }
            },
        ) { padding ->
            // Each tab starts at its own top.
            val scroll = remember(tab) { ScrollState(0) }
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(scroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!allowed) {
                    Title()
                    Text("Musubi necesita acceso a la red local para encontrar y controlar tu televisor.")
                    Button({ ask.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }) { Text("Permitir") }
                    return@Column
                }
                vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                when {
                    vm.step == Step.CONNECTING -> {
                        Title()
                        Text("Conectando…")
                        TextButton({ vm.cancel() }) { Text("Cancelar") }
                    }
                    vm.step == Step.WAITING_CODE -> Code(vm)
                    vm.paired -> Paired(vm, tab)
                    else -> Devices(vm)
                }
            }
        }
    }

    @Composable
    private fun Title() = Text("Musubi", style = MaterialTheme.typography.headlineMedium)

    @Composable
    private fun Paired(vm: RemoteViewModel, tab: Tab) {
        val link by vm.link.collectAsStateWithLifecycle()
        // The connection state stays visible on every tab.
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = CircleShape) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The text says the state too; the dot is only a quick glance.
                val dot = if (link is LinkState.Connected) Color(0xFF4CC38A) else MaterialTheme.colorScheme.tertiary
                Box(Modifier.size(8.dp).background(dot, CircleShape))
                Text(
                    vm.alias.ifBlank { vm.announcedName } + " · " + status(link),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        if (link is LinkState.Waiting || link is LinkState.Failed || link == LinkState.Stopped) {
            Button({ vm.reconnect() }) { Text("Reconectar ahora") }
        }
        when (tab) {
            Tab.CONTROL -> {
                var typing by rememberSaveable { mutableStateOf(false) }
                RemoteScreen(link, openKeyboard = { typing = true }, launch = vm::launchApp, send = vm::send)
                if (typing) {
                    KeyboardDialog(
                        field = (link as? LinkState.Connected)?.fieldText,
                        editText = vm::editText,
                        searchYouTube = vm::searchYouTube,
                        sendKey = { vm.send(it, RemoteDirection.SHORT) },
                    ) { typing = false }
                }
            }
            Tab.APPS -> AppsScreen(link, vm.settings.appOrder - vm.settings.hiddenApps, vm::launchApp)
            Tab.TOUCHPAD -> TouchpadScreen(link is LinkState.Connected) { vm.send(it, RemoteDirection.SHORT) }
            Tab.SETTINGS -> SettingsScreen(
                vm.settings,
                tvName = vm.alias,
                defaultName = vm.announcedName,
                rename = vm::rename,
                disconnect = if (link == LinkState.Stopped) null else vm::disconnect,
                forget = vm::forget,
            )
        }
    }

    @Composable
    private fun Devices(vm: RemoteViewModel) {
        Title()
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
        Title()
        Text("Escribe el código que muestra el televisor")
        OutlinedTextField(code, { code = it.uppercase().take(6) }, label = { Text("Código") }, singleLine = true)
        Button({ vm.submitCode(code) }, enabled = code.length == 6) { Text("Emparejar") }
        TextButton({ vm.cancel() }) { Text("Cancelar") }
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
