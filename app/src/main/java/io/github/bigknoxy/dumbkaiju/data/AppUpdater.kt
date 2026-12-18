package io.github.bigknoxy.dumbkaiju.data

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

data class AppUpdateInfo(
    val version: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkUrl: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val update: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface DownloadInstallResult {
    data object InstallerLaunched : DownloadInstallResult
    data object PermissionRequired : DownloadInstallResult
    data class Error(val message: String) : DownloadInstallResult
}

object AppUpdater {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/bigknoxy/dumbkaiju/releases/latest"
    private const val USER_AGENT = "DumbKaiju-Android"
    private const val GITHUB_ACCEPT = "application/vnd.github+json"
    private const val PHONE_APK_PREFIX = "dumbkaiju-phone-"
    private const val APK_EXTENSION = ".apk"
    private const val MAX_REDIRECTS = 5

    const val CHECK_THROTTLE_MILLIS: Long = 6L * 60L * 60L * 1000L

    fun getInstalledVersionName(context: Context): String {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return (packageInfo.versionName ?: "0.0.0").removePrefix("v").removePrefix("V")
    }

    fun isNewerVersion(remote: String, installed: String): Boolean {
        val remoteSemVer = parseSemVer(remote) ?: return false
        val installedSemVer = parseSemVer(installed) ?: return false
        if (remoteSemVer.first != installedSemVer.first) {
            return remoteSemVer.first > installedSemVer.first
        }
        if (remoteSemVer.second != installedSemVer.second) {
            return remoteSemVer.second > installedSemVer.second
        }
        return remoteSemVer.third > installedSemVer.third
    }

    private fun parseSemVer(raw: String): Triple<Int, Int, Int>? {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isBlank()) return null
        val parts = cleaned.split('.')
        if (parts.isEmpty() || parts.size > 3) return null
        val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return Triple(major, minor, patch)
    }

    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val installedVersion = getInstalledVersionName(context)
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", GITHUB_ACCEPT)
                setRequestProperty("User-Agent", USER_AGENT)
            }

            val status = connection.responseCode
            if (status !in 200..299) {
                return@withContext UpdateCheckResult.Error("HTTP $status")
            }

            val bodyText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(bodyText)

            val tagName = json.optString("tag_name", "").trim()
            val remoteVersion = tagName.removePrefix("v").removePrefix("V")
            if (remoteVersion.isBlank() || parseSemVer(remoteVersion) == null) {
                return@withContext UpdateCheckResult.Error("INVALID RELEASE TAG")
            }

            val releaseName = json.optString("name", "").ifBlank { "v$remoteVersion" }
            val releaseNotes = json.optString("body", "")

            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "")
                    if (assetName.startsWith(PHONE_APK_PREFIX) && assetName.endsWith(APK_EXTENSION)) {
                        apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }

            if (isNewerVersion(remote = remoteVersion, installed = installedVersion)) {
                if (apkUrl == null) {
                    return@withContext UpdateCheckResult.Error("NO PHONE APK ASSET")
                }
                UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        version = remoteVersion,
                        releaseName = releaseName,
                        releaseNotes = releaseNotes,
                        apkUrl = apkUrl
                    )
                )
            } else {
                UpdateCheckResult.UpToDate(installedVersion)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message?.uppercase()?.take(40) ?: "NETWORK ERROR")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadAndInstallUpdate(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): DownloadInstallResult = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "dumbkaiju-update.apk")
        val tempFile = File(updatesDir, "dumbkaiju-update.apk.tmp")

        var connection: HttpURLConnection? = null
        try {
            connection = openFollowingRedirects(apkUrl)
            val status = connection.responseCode
            if (status !in 200..299) {
                return@withContext DownloadInstallResult.Error("HTTP $status")
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L
            var lastReportedPercent = -1

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val percent = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                withContext(Dispatchers.Main) {
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                    output.fd.sync()
                }
            }

            if (apkFile.exists()) {
                apkFile.delete()
            }
            if (!tempFile.renameTo(apkFile)) {
                tempFile.copyTo(apkFile, overwrite = true)
                tempFile.delete()
            }

            withContext(Dispatchers.Main) {
                onProgress(100)
                if (!context.packageManager.canRequestPackageInstalls()) {
                    val settingsIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                    DownloadInstallResult.PermissionRequired
                } else {
                    val apkUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        apkFile
                    )
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                        addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_ACTIVITY_NEW_TASK
                        )
                    }
                    context.startActivity(installIntent)
                    DownloadInstallResult.InstallerLaunched
                }
            }
        } catch (e: Exception) {
            tempFile.delete()
            DownloadInstallResult.Error(e.message?.uppercase()?.take(40) ?: "DOWNLOAD ERROR")
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowingRedirects(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("REDIRECT WITHOUT LOCATION")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("TOO MANY REDIRECTS")
    }
}
