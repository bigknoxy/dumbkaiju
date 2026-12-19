package io.github.bigknoxy.dumbkaiju.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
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

enum class UpdateDownloadStatus {
    PENDING,
    RUNNING,
    SUCCESSFUL,
    FAILED
}

data class UpdateDownloadState(
    val status: UpdateDownloadStatus,
    val progressPercent: Int,
    val errorMessage: String? = null
)

object AppUpdater {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/bigknoxy/dumbkaiju/releases/latest"
    private const val USER_AGENT = "DumbKaiju-Android"
    private const val GITHUB_ACCEPT = "application/vnd.github+json"
    private const val PHONE_APK_PREFIX = "dumbkaiju-phone-"
    private const val APK_EXTENSION = ".apk"

    private const val PREFS_NAME = "dumbkaiju_updater"
    private const val KEY_ACTIVE_DOWNLOAD_ID = "active_download_id"
    private const val NO_DOWNLOAD_ID = -1L
    const val UPDATE_APK_FILENAME = "dumbkaiju-update.apk"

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

    private fun updaterPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getUpdateApkFile(context: Context): File? {
        val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        return File(downloadsDir, UPDATE_APK_FILENAME)
    }

    fun getActiveDownloadId(context: Context): Long =
        updaterPrefs(context).getLong(KEY_ACTIVE_DOWNLOAD_ID, NO_DOWNLOAD_ID)

    fun clearActiveDownloadId(context: Context) {
        synchronized(this) {
            updaterPrefs(context).edit().remove(KEY_ACTIVE_DOWNLOAD_ID).apply()
        }
    }

    /**
     * Atomically verifies [downloadId] is the active download and clears it so only one
     * caller (receiver or ViewModel) launches the installer or handles completion.
     */
    fun consumeActiveDownloadIdIfMatches(context: Context, downloadId: Long): Boolean {
        if (downloadId <= 0L) return false
        synchronized(this) {
            val prefs = updaterPrefs(context)
            if (prefs.getLong(KEY_ACTIVE_DOWNLOAD_ID, NO_DOWNLOAD_ID) != downloadId) {
                return false
            }
            prefs.edit().remove(KEY_ACTIVE_DOWNLOAD_ID).apply()
            return true
        }
    }

    fun enqueueUpdateDownload(context: Context, apkUrl: String): Long? {
        val manager = context.getSystemService(DownloadManager::class.java) ?: return null
        val staleApk = getUpdateApkFile(context) ?: return null
        if (staleApk.exists()) {
            staleApk.delete()
        }

        val request = DownloadManager.Request(Uri.parse(apkUrl)).apply {
            setTitle("DumbKaiju Update")
            setDescription("Downloading latest DumbKaiju APK")
            setMimeType("application/vnd.android.package-archive")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                UPDATE_APK_FILENAME
            )
        }

        val downloadId = manager.enqueue(request)
        synchronized(this) {
            updaterPrefs(context).edit().putLong(KEY_ACTIVE_DOWNLOAD_ID, downloadId).apply()
        }
        return downloadId
    }

    fun queryDownloadStatus(context: Context, downloadId: Long): UpdateDownloadState {
        if (downloadId <= 0L) {
            return UpdateDownloadState(UpdateDownloadStatus.FAILED, 0, "INVALID DOWNLOAD ID")
        }
        val manager = context.getSystemService(DownloadManager::class.java)
            ?: return UpdateDownloadState(UpdateDownloadStatus.FAILED, 0, "DOWNLOAD MANAGER UNAVAILABLE")

        val query = DownloadManager.Query().setFilterById(downloadId)
        manager.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) {
                return UpdateDownloadState(UpdateDownloadStatus.FAILED, 0, "DOWNLOAD REMOVED")
            }

            val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val downloadedCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)

            val rawStatus = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_FAILED
            val bytesDownloaded = if (downloadedCol >= 0) cursor.getLong(downloadedCol) else 0L
            val bytesTotal = if (totalCol >= 0) cursor.getLong(totalCol) else -1L
            val reason = if (reasonCol >= 0) cursor.getInt(reasonCol) else 0

            val progressPercent = when {
                rawStatus == DownloadManager.STATUS_SUCCESSFUL -> 100
                bytesTotal > 0L -> ((bytesDownloaded * 100L) / bytesTotal).toInt().coerceIn(0, 100)
                else -> 0
            }

            val status = when (rawStatus) {
                DownloadManager.STATUS_PENDING,
                DownloadManager.STATUS_PAUSED -> UpdateDownloadStatus.PENDING
                DownloadManager.STATUS_RUNNING -> UpdateDownloadStatus.RUNNING
                DownloadManager.STATUS_SUCCESSFUL -> UpdateDownloadStatus.SUCCESSFUL
                else -> UpdateDownloadStatus.FAILED
            }

            val errorMessage = if (status == UpdateDownloadStatus.FAILED) {
                formatDownloadError(reason)
            } else {
                null
            }

            return UpdateDownloadState(
                status = status,
                progressPercent = progressPercent,
                errorMessage = errorMessage
            )
        }

        return UpdateDownloadState(UpdateDownloadStatus.FAILED, 0, "QUERY FAILED")
    }

    fun launchApkInstaller(context: Context, apkFile: File): DownloadInstallResult {
        if (!apkFile.exists()) {
            return DownloadInstallResult.Error("APK FILE MISSING")
        }
        return try {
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
        } catch (e: Exception) {
            DownloadInstallResult.Error(e.message?.uppercase()?.take(40) ?: "INSTALL ERROR")
        }
    }

    private fun formatDownloadError(reason: Int): String = when (reason) {
        in 400..599 -> "HTTP $reason"
        DownloadManager.ERROR_FILE_ERROR -> "FILE ERROR"
        DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "UNHANDLED HTTP CODE"
        DownloadManager.ERROR_HTTP_DATA_ERROR -> "HTTP DATA ERROR"
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "TOO MANY REDIRECTS"
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "INSUFFICIENT SPACE"
        DownloadManager.ERROR_DEVICE_NOT_FOUND -> "STORAGE NOT FOUND"
        DownloadManager.ERROR_CANNOT_RESUME -> "CANNOT RESUME"
        DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "FILE ALREADY EXISTS"
        else -> "DOWNLOAD FAILED"
    }
}
