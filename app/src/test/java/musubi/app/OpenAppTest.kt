package musubi.app

import musubi.protocol.Failure
import musubi.protocol.LinkState
import musubi.protocol.TvEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenAppTest {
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
