package com.stpplay.android.download

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.PlatformScheduler
import androidx.media3.exoplayer.scheduler.Scheduler
import com.stpplay.android.MainActivity
import com.stpplay.android.R
import dagger.hilt.android.EntryPointAccessors

/** Serviço que mantém os downloads rodando com o app fechado, com notificação de progresso. */
@OptIn(UnstableApi::class)
class StpDownloadService : DownloadService(
    NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    CHANNEL_ID,
    R.string.download_channel_name,
    0
) {
    private val offline: OfflineDownloads
        get() = EntryPointAccessors.fromApplication(applicationContext, OfflineEntryPoint::class.java).offlineDownloads()

    override fun getDownloadManager(): DownloadManager = offline.downloadManager

    // Retoma sozinho quando a internet volta, mesmo com o app fechado
    override fun getScheduler(): Scheduler = PlatformScheduler(this, JOB_ID)

    override fun getForegroundNotification(downloads: MutableList<Download>, notMetRequirements: Int): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return DownloadNotificationHelper(this, CHANNEL_ID).buildProgressNotification(
            this, android.R.drawable.stat_sys_download, open, null, downloads, notMetRequirements
        )
    }

    private companion object {
        const val NOTIFICATION_ID = 7301
        const val JOB_ID = 7302
        const val CHANNEL_ID = "offline_downloads"
    }
}
