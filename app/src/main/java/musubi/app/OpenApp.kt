package musubi.app

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import musubi.protocol.LinkState
import musubi.protocol.TvEntry
import org.json.JSONArray
import org.json.JSONObject

/** How long a TV may take to boot, and how long it needs after that before it opens apps. */
internal const val BOOT_WAIT_MS = 60_000L
internal const val SETTLE_MS = 3_000L
/** From the infrared power-on until the TV listens to app buttons; a guess, to be tried on a TV. */
internal const val IR_BOOT_MS = 12_000L

/** How long an app has to stay on screen to count as opened, and how many times it is asked for. */
private const val CONFIRM_MS = 5_000L
internal const val OPEN_TRIES = 5

/**
 * For a TV that was just woken and says which app it shows (webOS): while booting it may ignore the
 * request or cover the app with its own, so it is asked again until the app stays. False if it never did.
 */
internal suspend fun openUntilShown(link: StateFlow<LinkState>, app: String, launch: (String) -> Unit): Boolean {
    repeat(OPEN_TRIES) {
        link.first { it is LinkState.Connected && it.isOn }
        delay(SETTLE_MS)
        launch(app)
        delay(CONFIRM_MS)
        if ((link.value as? LinkState.Connected)?.currentApp == app) return true
    }
    return false
}

internal enum class Open { NOW, AFTER_POWER, AFTER_WAKE }

/** Android TV stays connected in standby; an LG TV drops off and has to be woken by its network card. */
internal fun howToOpen(state: LinkState, canWake: Boolean) = when {
    state is LinkState.Connected -> if (state.isOn) Open.NOW else Open.AFTER_POWER
    canWake -> Open.AFTER_WAKE
    else -> Open.NOW
}

internal fun encodeApps(apps: List<TvEntry>) = JSONArray(
    apps.map { JSONObject().put("id", it.id).put("title", it.title).put("icon", it.icon).put("color", it.color) },
).toString()

internal fun decodeApps(text: String): List<TvEntry> = runCatching {
    val array = JSONArray(text)
    (0 until array.length()).map {
        val app = array.getJSONObject(it)
        TvEntry(app.getString("id"), app.getString("title"), app.optString("icon"), app.optString("color"))
    }
}.getOrDefault(emptyList())
