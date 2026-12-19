package io.github.bigknoxy.dumbkaiju.data

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class UpdateDownloadReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return

        val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return
        if (AppUpdater.getActiveDownloadId(context) != downloadId) return

        val downloadState = AppUpdater.queryDownloadStatus(context, downloadId)
        when (downloadState.status) {
            UpdateDownloadStatus.SUCCESSFUL -> {
                if (!AppUpdater.consumeActiveDownloadIdIfMatches(context, downloadId)) return
                val apkFile = AppUpdater.getUpdateApkFile(context) ?: return
                AppUpdater.launchApkInstaller(context, apkFile)
            }

            UpdateDownloadStatus.FAILED -> {
                AppUpdater.consumeActiveDownloadIdIfMatches(context, downloadId)
            }

            UpdateDownloadStatus.PENDING,
            UpdateDownloadStatus.RUNNING -> Unit
        }
    }
}
