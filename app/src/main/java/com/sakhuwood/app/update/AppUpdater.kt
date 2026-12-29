package com.sakhuwood.app.update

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
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val releasePageUrl: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(
        val info: UpdateInfo,
        val progress: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateState
    data class ReadyToInstall(
        val info: UpdateInfo,
        val apkFile: File,
        val needsInstallPermission: Boolean = false,
    ) : UpdateState
    data class Error(
        val message: String,
        val info: UpdateInfo? = null,
    ) : UpdateState
}

/**
 * Checks GitHub Releases for a newer APK, downloads it to app cache, and hands it off to
 * Android's package installer via FileProvider for an in-place update (data is preserved).
 */
object AppUpdater {
    const val GITHUB_REPO = "ak2968028-collab/sakhu_android"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_REPO/releases"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val APK_FILE_NAME = "sakhu-update.apk"

    /** Pure comparison: prefers explicit versionCode when available, otherwise compares semver strings. */
    fun isNewerVersion(
        remoteCode: Int?,
        remoteName: String,
        localCode: Int,
        localName: String,
    ): Boolean {
        if (remoteCode != null && remoteCode > 0) {
            return remoteCode > localCode
        }
        val r = parseSemver(remoteName)
        val l = parseSemver(localName)
        val len = maxOf(r.size, l.size)
        for (i in 0 until len) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }

    internal fun parseSemver(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        if (cleaned.isEmpty()) return listOf(0)
        return cleaned.split(".").map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
    }

    /** Parses the GitHub latest-release JSON payload and optional companion version.json metadata. */
    fun parseReleaseJson(releaseJson: String, versionJson: String? = null): UpdateInfo? {
        val root = JSONObject(releaseJson)
        if (root.optBoolean("draft", false)) return null

        val tagName = root.optString("tag_name", "").trim()
        val body = root.optString("body", "").trim()
        val pageUrl = root.optString("html_url", RELEASES_PAGE_URL).ifBlank { RELEASES_PAGE_URL }

        val assets = root.optJSONArray("assets") ?: return null
        var apkUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            if (name.endsWith(".apk", ignoreCase = true)) {
                apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                break
            }
        }
        if (apkUrl == null) return null

        var remoteCode = 0
        var remoteName = tagName.removePrefix("v").removePrefix("V").ifBlank { tagName }
        var notes = body
        if (!versionJson.isNullOrBlank()) {
            runCatching {
                val vj = JSONObject(versionJson)
                remoteCode = vj.optInt("versionCode", 0)
                val vName = vj.optString("versionName", "").trim()
                if (vName.isNotEmpty()) remoteName = vName
                val vNotes = vj.optString("notes", "").trim()
                if (vNotes.isNotEmpty() && notes.isBlank()) notes = vNotes
            }
        }
        return UpdateInfo(
            versionCode = remoteCode,
            versionName = remoteName,
            notes = notes,
            apkUrl = apkUrl,
            releasePageUrl = pageUrl,
        )
    }

    private fun extractVersionJsonUrl(releaseJson: String): String? {
        val assets = JSONObject(releaseJson).optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name", "").equals("version.json", ignoreCase = true)) {
                return asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
            }
        }
        return null
    }

    private fun openGet(urlStr: String, accept: String? = null): HttpURLConnection {
        var current = urlStr
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SakhuWood-Android")
                if (accept != null) setRequestProperty("Accept", accept)
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect missing Location")
                current = loc
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun fetchText(urlStr: String, accept: String? = null): Pair<Int, String> {
        val conn = openGet(urlStr, accept)
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            conn.disconnect()
        }
    }

    suspend fun checkForUpdate(
        currentVersionCode: Int,
        currentVersionName: String,
    ): UpdateState = withContext(Dispatchers.IO) {
        try {
            val (code, body) = fetchText(LATEST_RELEASE_API, "application/vnd.github+json")
            if (code == 404) {
                return@withContext UpdateState.UpToDate
            }
            if (code !in 200..299) {
                return@withContext UpdateState.Error("Could not check for updates (HTTP $code)")
            }
            val versionJsonUrl = extractVersionJsonUrl(body)
            val versionJson = versionJsonUrl?.let { url ->
                runCatching {
                    val (vc, vt) = fetchText(url)
                    if (vc in 200..299) vt else null
                }.getOrNull()
            }
            val info = parseReleaseJson(body, versionJson) ?: return@withContext UpdateState.UpToDate
            val newer = isNewerVersion(
                remoteCode = info.versionCode.takeIf { it > 0 },
                remoteName = info.versionName,
                localCode = currentVersionCode,
                localName = currentVersionName,
            )
            if (newer) UpdateState.Available(info) else UpdateState.UpToDate
        } catch (e: Exception) {
            UpdateState.Error(e.message ?: "Unable to reach update server")
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, APK_FILE_NAME)
        val temp = File(dir, "$APK_FILE_NAME.part")
        if (target.exists()) target.delete()
        if (temp.exists()) temp.delete()

        val conn = openGet(info.apkUrl)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download failed (HTTP $code)")
            }
            val total = conn.contentLengthLong
            var done = 0L
            var lastPct = -1
            conn.inputStream.use { input ->
                FileOutputStream(temp).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        output.write(buf, 0, read)
                        done += read
                        val pct = if (total > 0) ((done * 100L) / total).toInt().coerceIn(0, 100) else 0
                        if (pct != lastPct) {
                            lastPct = pct
                            withContext(Dispatchers.Main) {
                                onProgress(pct, done, total)
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            target
        } finally {
            conn.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    /**
     * Launches Android's installer for [apkFile].
     * Returns `true` if the installer was launched, or `false` if we redirected the user to grant
     * "Install unknown apps" permission first.
     */
    fun launchInstall(context: Context, apkFile: File): Boolean {
        if (!canInstallPackages(context)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }

    fun openReleasesPage(context: Context, url: String = RELEASES_PAGE_URL) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
