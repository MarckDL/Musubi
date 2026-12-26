package musubi.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeChoice(val title: String) { SYSTEM("Sistema"), LIGHT("Claro"), DARK("Oscuro") }

/** Preferences of this phone; forgetting the TV does not reset them. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", 0)

    var theme by mutableStateOf(ThemeChoice.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeChoice.DARK)
        private set
    var accent by mutableStateOf(prefs.getInt("accent", DEFAULT_ACCENT))
        private set
    /** What the keyboard does: search YouTube instead of typing on the TV. */
    var youTubeSearch by mutableStateOf(prefs.getBoolean("youTubeSearch", false))
        private set

    fun chooseYouTubeSearch(value: Boolean) {
        youTubeSearch = value
        prefs.edit().putBoolean("youTubeSearch", value).apply()
    }

    /** Volume as a strip to slide on, in place of the two buttons. */
    var volumeScroll by mutableStateOf(prefs.getBoolean("volumeScroll", false))
        private set

    fun chooseVolumeScroll(value: Boolean) {
        volumeScroll = value
        prefs.edit().putBoolean("volumeScroll", value).apply()
    }

    var reconnect by mutableStateOf(prefs.getBoolean("reconnect", true))
        private set
    var appOrder by mutableStateOf(arrange(tvApps.map { it.name }, prefs.getString("order", "").orEmpty().split("\n").map(::renamed)))
        private set
    var hiddenApps by mutableStateOf(prefs.getStringSet("hidden", null).orEmpty().map(::renamed).toSet())
        private set

    fun chooseTheme(value: ThemeChoice) {
        theme = value
        prefs.edit().putString("theme", value.name).apply()
    }

    fun chooseAccent(value: Int) {
        accent = value
        prefs.edit().putInt("accent", value).apply()
    }

    /** The version left for later; the launch dialog stops offering it. */
    val putOffUpdate: String? get() = prefs.getString("putOff", null)

    fun putOff(version: String) {
        prefs.edit().putString("putOff", version).apply()
    }

    fun setReconnectEnabled(value: Boolean) {
        reconnect = value
        prefs.edit().putBoolean("reconnect", value).apply()
    }

    fun moveApp(name: String, delta: Int) {
        appOrder = move(appOrder, name, delta)
        prefs.edit().putString("order", appOrder.joinToString("\n")).apply()
    }

    /** The order the app came with, all apps shown. */
    fun resetApps() {
        appOrder = tvApps.map { it.name }
        hiddenApps = emptySet()
        prefs.edit().remove("order").remove("hidden").apply()
    }

    fun showApp(name: String, visible: Boolean) {
        hiddenApps = if (visible) hiddenApps - name else hiddenApps + name
        prefs.edit().putStringSet("hidden", hiddenApps).apply()
    }
}

/** Apps saved under a name they no longer have. */
internal fun renamed(app: String) = if (app == "Max") "HBO Max" else app
