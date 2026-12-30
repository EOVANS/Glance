package dev.standplay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val GITHUB_REPO = "EOVANS/Glenten"
internal const val PROJECT_URL = "https://github.com/$GITHUB_REPO"
internal const val LATEST_RELEASE_URL = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
internal const val WEBSITE_URL = "https://glenten.pages.dev"
private const val USER_AGENT = "Glenten"

internal data class UpdateInfo(
    val version: String,
    val tag: String,
    val notes: String,
    val apkUrl: String?,
    val apkName: String?,
    val apkSize: Long,
)

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Latest(val version: String) : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Int) : UpdateState
    data class Ready(val info: UpdateInfo, val file: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

internal enum class InstallOutcome { Launched, Permission, Failed }

internal fun versionParts(version: String): List<Int> {
    val core = version.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
    if (core.isBlank()) return emptyList()
    return core.split('.').map { it.toIntOrNull() ?: return emptyList() }
}

internal fun isNewerVersion(remote: String, current: String): Boolean {
    val a = versionParts(remote)
    val b = versionParts(current)
    if (a.isEmpty() || b.isEmpty()) return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

internal fun parseLatestRelease(json: String): UpdateInfo? = runCatching {
    val root = JSONObject(json)
    val tag = root.optString("tag_name").trim().ifBlank { root.optString("name").trim() }
    val version = tag.removePrefix("v").removePrefix("V")
    if (version.isBlank()) return@runCatching null
    var url: String? = null
    var name: String? = null
    var size = -1L
    val assets = root.optJSONArray("assets")
    if (assets != null) for (i in 0 until assets.length()) {
        val asset = assets.optJSONObject(i) ?: continue
        val assetName = asset.optString("name")
        val assetUrl = asset.optString("browser_download_url")
        if (assetName.endsWith(".apk", ignoreCase = true) && assetUrl.startsWith("https://")) {
            name = assetName
            url = assetUrl
            size = asset.optLong("size", -1L)
            break
        }
    }
    UpdateInfo(version, tag, root.optString("body"), url, name, size)
}.getOrNull()

internal suspend fun fetchLatestRelease(): UpdateInfo = withContext(Dispatchers.IO) {
    val connection = URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.instanceFollowRedirects = true
        check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
        val text = connection.inputStream.bufferedReader().use { it.readText() }
        parseLatestRelease(text) ?: error("Invalid release")
    } finally {
        connection.disconnect()
    }
}

internal suspend fun downloadUpdate(context: Context, info: UpdateInfo, onProgress: (Int) -> Unit): File =
    withContext(Dispatchers.IO) {
        val url = info.apkUrl ?: error("No APK asset")
        val name = (info.apkName ?: "Glenten-${info.version}.apk").substringAfterLast('/')
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, name)
        val part = File(dir, "$name.part")
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.instanceFollowRedirects = true
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            val total = info.apkSize.takeIf { it > 0 } ?: connection.contentLengthLong
            part.outputStream().use { out ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        out.write(buffer, 0, count)
                        readTotal += count
                        if (total > 0) onProgress(((readTotal * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            if (info.apkSize > 0 && part.length() != info.apkSize) error("Incomplete download")
            if (file.exists()) file.delete()
            check(part.renameTo(file)) { "Cannot save update" }
            onProgress(100)
            file
        } catch (e: Exception) {
            part.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

internal suspend fun websiteReachable(url: String): Boolean = withContext(Dispatchers.IO) {
    val connection = runCatching { URL(url).openConnection() as HttpURLConnection }.getOrNull()
        ?: return@withContext false
    try {
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.instanceFollowRedirects = true
        connection.requestMethod = "GET"
        connection.responseCode in 200..399
    } catch (_: Exception) {
        false
    } finally {
        connection.disconnect()
    }
}

internal fun canRequestPackageInstalls(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

internal fun installApk(context: Context, file: File): InstallOutcome {
    if (!canRequestPackageInstalls(context)) {
        return runCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            InstallOutcome.Permission
        }.getOrDefault(InstallOutcome.Failed)
    }
    return runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        InstallOutcome.Launched
    }.getOrDefault(InstallOutcome.Failed)
}
