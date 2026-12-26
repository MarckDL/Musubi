package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Test
import remote.Remotemessage.RemoteKeyCode

class ChannelsTest {
    @Test fun `channel keys go to the TV as arrows and the rest unchanged`() {
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_UP, networkKey(RemoteKeyCode.KEYCODE_CHANNEL_UP))
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_DOWN, networkKey(RemoteKeyCode.KEYCODE_CHANNEL_DOWN))
        assertEquals(RemoteKeyCode.KEYCODE_VOLUME_UP, networkKey(RemoteKeyCode.KEYCODE_VOLUME_UP))
    }
}
