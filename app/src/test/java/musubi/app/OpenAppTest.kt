package musubi.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import musubi.protocol.Failure
import musubi.protocol.LinkState
import musubi.protocol.TvEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenAppTest {
    @Test fun `una LG recién encendida recibe la app hasta que queda en pantalla`() = runTest {
        val link = MutableStateFlow<LinkState>(LinkState.Connected(isOn = true, volume = null))
        var asked = 0
        // The first request is lost while the TV boots.
        val shown = openUntilShown(link, "netflix") {
            if (++asked == 2) link.value = LinkState.Connected(isOn = true, volume = null, currentApp = it)
        }
        assertEquals(true, shown)
        assertEquals(2, asked)
    }

    @Test fun `si la app no aparece deja de insistir`() = runTest {
        var asked = 0
        val link = MutableStateFlow<LinkState>(LinkState.Connected(isOn = true, volume = null))
        assertEquals(false, openUntilShown(link, "netflix") { asked++ })
        assertEquals(OPEN_TRIES, asked)
    }

    @Test fun `una tele apagada se enciende antes de abrir la app`() {
        assertEquals(Open.NOW, howToOpen(LinkState.Connected(isOn = true, volume = null), canWake = false))
        assertEquals(Open.AFTER_POWER, howToOpen(LinkState.Connected(isOn = false, volume = null), canWake = false))
        assertEquals(Open.AFTER_WAKE, howToOpen(LinkState.Failed(Failure.UNREACHABLE), canWake = true))
        assertEquals(Open.NOW, howToOpen(LinkState.Stopped, canWake = false))
    }

    @Test fun `la lista de apps de la tele se guarda y se recupera`() {
        val apps = listOf(TvEntry("a", "A", "http://tv/a.png", "#000000"), TvEntry("b", "B"))
        assertEquals(apps, decodeApps(encodeApps(apps)))
        assertEquals(emptyList<TvEntry>(), decodeApps(""))
    }
}
