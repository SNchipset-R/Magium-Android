package com.magium.rust

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
private data class GithubAssetDto(
    val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String,
    val size: Long = 0L,
)

@Serializable
private data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GithubAssetDto> = emptyList(),
)

data class UpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val title: String,
    val changelog: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val releasePageUrl: String,
    val isNewer: Boolean,
)

object MagiumUpdater {
    private const val LATEST_API_URL =
        "https://api.github.com/repos/SNchipset-R/Magium-Android/releases/latest"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun compareSemver(latestTag: String, currentVersion: String): Int {
        fun parse(v: String): List<Int> =
            v.trim().removePrefix("v").removePrefix("V")
                .substringBefore('-')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }

        val a = parse(latestTag)
        val b = parse(currentVersion)
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    suspend fun checkLatestRelease(currentVersion: String): Result<UpdateInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(LATEST_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Magium-Android-Updater")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    error("GitHub returned HTTP $code")
                }
                val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()

                val rel = json.decodeFromString<GithubReleaseDto>(raw)
                val apkAsset = rel.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                val cleanLatest = rel.tagName.trim().removePrefix("v").removePrefix("V")
                UpdateInfo(
                    latestVersion = cleanLatest,
                    currentVersion = currentVersion,
                    title = rel.name.ifBlank { "Magium v$cleanLatest" },
                    changelog = rel.body.ifBlank { "Bug fixes and improvements." },
                    apkUrl = apkAsset?.browserDownloadUrl ?: rel.htmlUrl,
                    apkSizeBytes = apkAsset?.size ?: 0L,
                    releasePageUrl = rel.htmlUrl,
                    isNewer = compareSemver(cleanLatest, currentVersion) > 0 && apkAsset != null,
                )
            }
        }

    suspend fun downloadAndInstallApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "magium-update.apk")
            if (outFile.exists()) outFile.delete()

            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 10000
                readTimeout = 20000
                setRequestProperty("User-Agent", "Magium-Android-Updater")
            }
            val total = conn.contentLengthLong.coerceAtLeast(1L)
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var copied = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        copied += read
                        onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            conn.disconnect()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(intent)
            }
        }
    }
}
