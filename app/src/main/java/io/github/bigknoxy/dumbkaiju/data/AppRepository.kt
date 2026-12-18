package io.github.bigknoxy.dumbkaiju.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppInfo(
    val label: String,
    val packageName: String
)

class AppRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    suspend fun loadLaunchableApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = queryIntentActivitiesCompat(launcherIntent)

        val selfPackage = context.packageName
        val seenPackages = HashSet<String>()
        val apps = ArrayList<AppInfo>(resolveInfos.size)

        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == selfPackage || !seenPackages.add(pkg)) continue
            val label = info.loadLabel(packageManager)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() } ?: pkg
            apps.add(AppInfo(label = label, packageName = pkg))
        }

        apps.sortBy { it.label.lowercase() }
        apps
    }

    fun launchApp(packageName: String): Boolean {
        return try {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun suggestDefaultEssentialPackages(installedApps: List<AppInfo>): Set<String> {
        val installedByPkg = installedApps.associateBy { it.packageName }
        val candidates = listOf(
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.messaging",
            "com.google.android.apps.messaging",
            "com.android.camera",
            "com.android.camera2",
            "com.google.android.GoogleCamera",
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.android.contacts",
            "com.google.android.contacts",
            "com.android.settings"
        )
        val selected = LinkedHashSet<String>()
        for (pkg in candidates) {
            if (installedByPkg.containsKey(pkg)) {
                selected.add(pkg)
                if (selected.size >= 6) break
            }
        }
        return selected
    }

    fun detectMusicApps(installedApps: List<AppInfo>): List<AppInfo> {
        val installedByPkg = installedApps.associateBy { it.packageName }
        val detected = LinkedHashMap<String, AppInfo>()
        val selfPackage = context.packageName

        val musicIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_MUSIC)
        }
        val resolveInfos = queryIntentActivitiesCompat(musicIntent)
        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == selfPackage || detected.containsKey(pkg)) continue
            val existing = installedByPkg[pkg]
            if (existing != null) {
                detected[pkg] = existing
            } else if (packageManager.getLaunchIntentForPackage(pkg) != null) {
                val label = info.loadLabel(packageManager)?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() } ?: pkg
                detected[pkg] = AppInfo(label = label, packageName = pkg)
            }
        }

        for (app in installedApps) {
            if (app.packageName in KNOWN_AUDIO_PACKAGES && !detected.containsKey(app.packageName)) {
                detected[app.packageName] = app
            }
        }

        return detected.values.sortedBy { it.label.lowercase() }
    }

    private fun queryIntentActivitiesCompat(intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
    }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"

        private val KNOWN_AUDIO_PACKAGES = setOf(
            SPOTIFY_PACKAGE,
            "com.google.android.apps.youtube.music",
            "com.apple.android.music",
            "com.aspiro.tidal",
            "com.soundcloud.android",
            "au.com.shiftyjelly.pocketcasts",
            "com.audible.application",
            "org.videolan.vlc",
            "com.pandora.android",
            "com.amazon.mp3",
            "deezer.android.app"
        )
    }
}
