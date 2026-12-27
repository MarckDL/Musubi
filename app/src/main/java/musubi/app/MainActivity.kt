package musubi.app

import android.Manifest
import android.app.UiModeManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.remember
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
            val accent = vm.settings.accent
            val colors = remember(accent, dark) { schemeFor(accent, dark) }
            // Android 12+ remembers this, so the launch screen matches the theme chosen here.
            LaunchedEffect(vm.settings.theme) {
                if (Build.VERSION.SDK_INT >= 31) {
                    getSystemService(UiModeManager::class.java).setApplicationNightMode(
                        when (vm.settings.theme) {
                            ThemeChoice.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                            ThemeChoice.LIGHT -> UiModeManager.MODE_NIGHT_NO
                            ThemeChoice.DARK -> UiModeManager.MODE_NIGHT_YES
                        },
                    )
                }
            }
            MaterialTheme(colorScheme = colors, typography = MusubiType) {
                Surface(Modifier.fillMaxSize()) { Screen() }
                WhatsNew()
                vm.update?.let { UpdateDialog(it, vm::closeUpdate) }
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
        val tv = vm.current
        // With a TV saved, searching for another one is a sheet over the current screen.
        val searching = tv != null && vm.adding && vm.step == Step.IDLE
        val pairing = vm.adding && !searching
        val showTabs = tv != null && !pairing &&
            (vm.infrared || allowed && tv.cert != null && vm.step == Step.IDLE)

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
            if (tv != null && vm.choosingBrand != null) {
                val known = tv.brand.takeIf { vm.choosingBrand == BrandFor.CURRENT }
                FloatingPanel("¿De qué marca es?", vm::cancelBrand) {
                    BrandPicker(known ?: suggestedBrand(vm.tvs), vm::chooseBrand, vm::cancelBrand)
                }
            } else if (searching) {
                FloatingPanel(if (vm.linking == null) "Agregar televisor" else "Conectar por Wi-Fi", vm::stopAdding) {
                    if (!allowed) {
                        Text("Para buscar la tele hace falta acceso a la red local.")
                        Button({ ask.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }) { Text("Permitir") }
                    } else {
                        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        val saved = vm.tvs.mapNotNullTo(mutableSetOf()) { it.name.takeIf { _ -> it.cert != null } }
                        DeviceList(vm.found, saved, vm.host, { vm.host = it }, vm::pair, vm::choose)
                        if (vm.error != null && vm.connectionLogText().isNotEmpty()) CopyLog(vm)
                    }
                    if (vm.hasInfrared && vm.linking == null) TextButton(vm::askBrand) { Text("Agregar por infrarrojos") }
                }
            }
            // The page slides a little towards the tab picked while it fades; the bar stays put.
            AnimatedContent(
                tab,
                transitionSpec = {
                    val side = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    val enter = fadeIn(tween(240, delayMillis = 60)) +
                        slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { side * it / 10 }
                    val exit = fadeOut(tween(120)) +
                        slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -side * it / 10 }
                    enter togetherWith exit
                },
                label = "tab",
            ) { tab ->
                // Each tab starts at its own top.
                Column(
                    // A phone-wide column, centred on tablets and in landscape.
                    Modifier.fillMaxSize().padding(padding).verticalScroll(remember { ScrollState(0) })
                        .wrapContentWidth().widthIn(max = 480.dp).fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = if (tab == Tab.CONTROL) 8.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (tab == Tab.CONTROL) 10.dp else 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (tv == null && vm.choosingBrand != null) {
                        BackHandler(onBack = vm::cancelBrand)
                        ChooseBrand(suggestedBrand(vm.tvs), vm::chooseBrand, vm::cancelBrand)
                        return@Column
                    }
                    if (pairing) BackHandler(onBack = vm::stopAdding)
                    if (vm.infrared && !pairing) {
                        Infrared(vm, tab)
                        return@Column
                    }
                    // Infrared needs no network, so it is offered before the permission too.
                    val otherWays: @Composable () -> Unit = {
                        if (vm.hasInfrared && vm.linking == null) TextButton(vm::askBrand) { Text("Usar infrarrojos, sin Wi-Fi") }
                        if (vm.adding) TextButton(vm::stopAdding) { Text("Volver") }
                    }
                    if (!allowed) {
                        Permission { ask.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }
                        otherWays()
                        return@Column
                    }
                    vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    when {
                        vm.step == Step.CONNECTING -> Connecting(vm::cancel)
                        vm.step == Step.WAITING_CODE -> Code(vm::submitCode, vm::cancel)
                        vm.step == Step.WAITING_PROMPT -> Prompt(vm::cancel)
                        !pairing && vm.current?.cert != null -> Paired(vm, tab)
                        else -> {
                            val saved = vm.tvs.mapNotNullTo(mutableSetOf()) { tv -> tv.name.takeIf { tv.cert != null } }
                            Devices(vm.found, saved, vm.host, { vm.host = it }, vm::pair, vm::choose)
                            otherWays()
                            if (vm.error != null && vm.connectionLogText().isNotEmpty()) CopyLog(vm)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Paired(vm: RemoteViewModel, tab: Tab) {
        val link by vm.link.collectAsStateWithLifecycle()
        // The connection state stays visible on every tab.
        // The text says the state too; the dot is only a quick glance.
        // Settings switches TV with its own cards.
        if (tab != Tab.SETTINGS) TvPill(
            vm,
            // Off and unreachable look the same from here; for an LG that can be woken, off is the usual one.
            if (link is LinkState.Waiting && vm.canWake && vm.current?.macs?.isNotEmpty() == true) {
                "Apagado o fuera de la red. Toca encender o una app."
            } else {
                status(link)
            },
            if (link is LinkState.Connected) Color(0xFF4CC38A) else MaterialTheme.colorScheme.tertiary,
        )
        if (tab != Tab.SETTINGS && (link is LinkState.Waiting || link is LinkState.Failed || link == LinkState.Stopped)) {
            Button({ vm.reconnect() }) { Text("Reconectar ahora") }
            if (vm.hasInfrared && vm.current?.mayUseInfrared == true) {
                TextButton({ vm.useInfrared(true) }) { Text("Usar infrarrojos") }
            }
        }
        val lg = vm.current?.kind == TvKind.WEBOS
        if (lg && tab != Tab.SETTINGS && link is LinkState.Failed) CopyLog(vm)
        when (tab) {
            Tab.CONTROL -> {
                var typing by rememberSaveable { mutableStateOf(false) }
                val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    if (it) vm.talk() else vm.microphoneDenied()
                }
                RemoteScreen(
                    link,
                    openKeyboard = { typing = true },
                    launch = vm::launchApp,
                    send = vm::send,
                    volumeScroll = vm.settings.volumeScroll,
                    webOs = lg,
                    canWake = vm.canWake,
                    // webOS has no known way to receive voice.
                    talk = if (lg) null else { {
                        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) vm.talk() else microphone.launch(Manifest.permission.RECORD_AUDIO)
                    } },
                )
                if (vm.listening) Listening(vm::finishTalking)
                if (typing) {
                    KeyboardDialog(
                        field = (link as? LinkState.Connected)?.fieldText,
                        editText = vm::editText,
                        forgetTyped = vm::forgetTyped,
                        youTube = vm.settings.youTubeSearch,
                        chooseYouTube = vm.settings::chooseYouTubeSearch,
                        searchYouTube = if (lg) null else vm::searchYouTube,
                        sendKey = { vm.send(it, RemoteDirection.SHORT) },
                    ) { typing = false }
                }
            }
            Tab.APPS -> if (lg) {
                TvApps(link, vm::launchApp, vm::appIcon, if (vm.canWake) vm.rememberedApps else emptyList())
            } else {
                AppsScreen(link, vm.settings, vm::launchApp)
            }
            Tab.TOUCHPAD -> TouchpadScreen(link is LinkState.Connected) { vm.send(it, RemoteDirection.SHORT) }
            Tab.SETTINGS -> SettingsScreen(vm, link) { copyLog(vm) }
        }
    }

    /** The same tabs by infrared: what needs an answer from the TV is missing. */
    @Composable
    private fun Infrared(vm: RemoteViewModel, tab: Tab) {
        val brand = vm.current?.brand ?: return
        if (tab != Tab.SETTINGS) TvPill(vm, "Infrarrojos · apunta al televisor", MaterialTheme.colorScheme.tertiary)
        when (tab) {
            Tab.CONTROL -> RemoteScreen(
                LinkState.Stopped,
                openKeyboard = {},
                launch = {},
                send = vm::send,
                infrared = true,
                volumeScroll = vm.settings.volumeScroll,
            )
            Tab.APPS -> AppsScreen(
                LinkState.Stopped,
                vm.settings,
                launch = {},
                sendInfrared = vm::sendInfrared,
                brand = brand,
                powerOnAndOpen = if (brand == IrBrand.LG) vm::powerOnAndOpen else null,
            )
            Tab.TOUCHPAD -> TouchpadScreen(enabled = true) { vm.send(it, RemoteDirection.SHORT) }
            Tab.SETTINGS -> SettingsScreen(vm, LinkState.Stopped) { copyLog(vm) }
        }
    }

    private fun copyLog(vm: RemoteViewModel) = getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText("Musubi", vm.connectionLogText()))

    @Composable
    private fun CopyLog(vm: RemoteViewModel) = TextButton({ copyLog(vm) }) { Text("Copiar registro de conexión") }

    /** Which TV is being controlled and how; tapping it changes TV or adds one. */
    @Composable
    private fun TvPill(vm: RemoteViewModel, state: String, dot: Color) = Box {
        var open by remember { mutableStateOf(false) }
        Surface(onClick = { open = true }, color = MaterialTheme.colorScheme.surfaceContainer, shape = CircleShape) {
            Row(
                Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).background(dot, CircleShape))
                Text(
                    "${vm.current?.label} · $state",
                    Modifier.weight(1f, fill = false).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.labelLarge,
                )
                Icon(Icons.Rounded.ArrowDropDown, "Cambiar de televisor")
            }
        }
        if (open) TvMenu(vm.tvs, vm.current?.id, vm::select, { vm.startAdding() }) { open = false }
    }

    private fun status(link: LinkState) = when (link) {
        LinkState.Stopped -> "Desconectado"
        LinkState.Connecting -> "Conectando…"
        LinkState.Prompting -> "Acepta el aviso en el televisor"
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
