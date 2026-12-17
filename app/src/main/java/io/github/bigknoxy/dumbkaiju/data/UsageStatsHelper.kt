package io.github.bigknoxy.dumbkaiju.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class AppUsageSummary(
    val packageName: String,
    val appLabel: String,
    val totalTimeMillis: Long
)

data class DailyUsageReport(
    val hasAccess: Boolean,
    val totalScreenTimeMillis: Long,
    val topApps: List<AppUsageSummary>
) {
    val totalScreenTimeMinutes: Int
        get() = (totalScreenTimeMillis / 60_000L).toInt()
}

class UsageStatsHelper(private val context: Context) {

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun createUsageAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createUsageAccessSettingsFallbackIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createAppDetailsSettingsIntent(): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun getTodayUsageReport(
        knownLabels: Map<String, String> = emptyMap()
    ): DailyUsageReport = withContext(Dispatchers.IO) {
        if (!hasUsageAccess()) {
            return@withContext DailyUsageReport(
                hasAccess = false,
                totalScreenTimeMillis = 0L,
                topApps = emptyList()
            )
        }

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext DailyUsageReport(
                hasAccess = true,
                totalScreenTimeMillis = 0L,
                topApps = emptyList()
            )

        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val aggregated = usageStatsManager.queryAndAggregateUsageStats(startOfDay, now)
        if (aggregated.isNullOrEmpty()) {
            return@withContext DailyUsageReport(
                hasAccess = true,
                totalScreenTimeMillis = 0L,
                topApps = emptyList()
            )
        }

        val selfPackage = context.packageName
        val pm = context.packageManager

        val entries = aggregated.values
            .filter { it.packageName != selfPackage && it.totalTimeInForeground > 0L }
            .map { stats ->
                val label = knownLabels[stats.packageName]
                    ?: resolveAppLabel(pm, stats.packageName)
                AppUsageSummary(
                    packageName = stats.packageName,
                    appLabel = label,
                    totalTimeMillis = stats.totalTimeInForeground
                )
            }
            .sortedByDescending { it.totalTimeMillis }

        val totalMillis = entries.sumOf { it.totalTimeMillis }
        DailyUsageReport(
            hasAccess = true,
            totalScreenTimeMillis = totalMillis,
            topApps = entries.take(5)
        )
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString().ifBlank { packageName }
        } catch (_: Exception) {
            packageName
        }
    }
}
