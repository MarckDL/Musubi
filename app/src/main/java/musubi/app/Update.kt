package musubi.app

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val LATEST = "https://api.github.com/repos/MarckDL/Musubi/releases/latest"

/** [notes] is what the release says changed; blank when it says nothing. */
class Release(val version: String, val apkUrl: String, val notes: String = "")

fun isNewer(version: String, than: String): Boolean {
    fun parts(text: String) = text.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    val new = parts(version)
    val old = parts(than)
    for (i in 0 until maxOf(new.size, old.size)) {
        val difference = new.getOrElse(i) { 0 } - old.getOrElse(i) { 0 }
        if (difference != 0) return difference > 0
    }
    return false
}

/** What the app offers on its own: something newer the user did not leave for later. */
fun offer(latest: Release?, current: String, putOff: String?): Release? =
    latest?.takeIf { isNewer(it.version, current) && it.version != putOff }

/** Null when the release has no APK attached on GitHub. */
fun parseRelease(json: String): Release? {
    val release = JSONObject(json)
    val assets = release.getJSONArray("assets")
    val url = (0 until assets.length())
        .map { assets.getJSONObject(it).getString("browser_download_url") }
        .firstOrNull { it.startsWith("https://github.com/") && it.endsWith(".apk") } ?: return null
    // optString would turn a JSON null into the text "null".
    val notes = if (release.isNull("body")) "" else release.getString("body").trim()
    return Release(release.getString("tag_name").removePrefix("v"), url, notes)
}

private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 10_000
    readTimeout = 30_000
}

/** Null when nothing is published yet. Blocking. */
fun latestRelease(): Release? {
    val connection = open(LATEST)
    if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null
    return parseRelease(connection.inputStream.bufferedReader().use { it.readText() })
}

/** Blocking. */
fun download(context: Context, release: Release): File {
    val file = File(context.cacheDir, "musubi-update.apk")
    open(release.apkUrl).inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
    // Android itself rejects another signature; this rejects another app.
    check(context.packageManager.getPackageArchiveInfo(file.path, 0)?.packageName == context.packageName)
    return file
}

suspend fun downloadAndInstall(context: Context, release: Release) =
    install(context, withContext(Dispatchers.IO) { download(context, release) })

/** Hands the APK to the system installer, which asks the user before doing anything. */
fun install(context: Context, apk: File) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", apk)
    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
