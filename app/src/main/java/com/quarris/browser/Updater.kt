package com.quarris.browser

import android.content.Context
import android.content.Intent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL

private const val LATEST_RELEASE = "https://api.github.com/repos/quarris/browser/releases/latest"

class Update(val version: Int, val url: String)

class Updater(private val context: Context) {
    var update by mutableStateOf<Update?>(null)
        private set
    var downloading by mutableStateOf(false)
        private set

    suspend fun check() {
        update = withContext(Dispatchers.IO) { runCatching { fetchLatest() }.getOrNull() }
            ?.takeIf { it.version > BuildConfig.VERSION_CODE }
    }

    fun dismiss() {
        update = null
    }

    suspend fun install(update: Update) {
        downloading = true
        val file = File(context.cacheDir, "update.apk")
        val downloaded = withContext(Dispatchers.IO) {
            runCatching { URL(update.url).openStream().use { input -> file.outputStream().use { input.copyTo(it) } } }.isSuccess
        }
        downloading = false
        if (downloaded) context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(FileProvider.getUriForFile(context, "${context.packageName}.files", file), "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    private fun fetchLatest(): Update {
        val release = JSONObject(URL(LATEST_RELEASE).readText())
        val assets = release.getJSONArray("assets")
        val apk = (0 until assets.length()).map(assets::getJSONObject).first { it.getString("name").endsWith(".apk") }
        return Update(release.getString("tag_name").removePrefix("v").toInt(), apk.getString("browser_download_url"))
    }
}

@Composable
fun UpdateDialog(updater: Updater) {
    LaunchedEffect(Unit) { updater.check() }
    val update = updater.update ?: return
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = updater::dismiss,
        title = { Text("Update available") },
        text = { Text(if (updater.downloading) "Downloading…" else "Version ${update.version} is ready to install.") },
        confirmButton = {
            TextButton({ scope.launch { updater.install(update) } }, enabled = !updater.downloading, shape = MaterialTheme.shapes.extraSmall) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(updater::dismiss, shape = MaterialTheme.shapes.extraSmall) { Text("Later") }
        }
    )
}
