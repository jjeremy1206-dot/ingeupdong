package com.ingeupdong.android.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ingeupdong.android.R
import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.Region

/** 새 1위 로컬 알림 생성·표시. 서버·FCM 없이 기기에서 직접 띄운다. */
object NewTopNotifier {

    const val CHANNEL_ID = "new_top_ranking"
    const val CHANNEL_NAME = "새 1위 알림"
    private const val NOTIFICATION_ID_DOMESTIC = 1101
    private const val NOTIFICATION_ID_GLOBAL = 1102
    private const val REQUEST_CODE_DOMESTIC = 2101
    private const val REQUEST_CODE_GLOBAL = 2102

    /** 알림을 띄울 수 있는 상태인지(Android 13+ 는 POST_NOTIFICATIONS 권한 포함). */
    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "국내·국외 일간 인급동 1위가 바뀌면 알려 드려요."
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * 알림 1건을 띄운다.
     * 탭하면 앱이 열려 해당 영상이 있는 탭(국내/국외 · 일간)으로 이동한다. 유튜브로 바로 보내지 않는다.
     */
    fun show(context: Context, change: NewTopChange) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val target = NotificationTarget(
            region = change.region,
            period = Period.DAILY,
            videoId = change.videoId,
        )
        val requestCode = when (change.region) {
            Region.DOMESTIC -> REQUEST_CODE_DOMESTIC
            Region.GLOBAL -> REQUEST_CODE_GLOBAL
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            NotificationTarget.intentFor(context, target),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_new_top)
            .setColor(0xFFFF4B3E.toInt())
            .setContentTitle(change.notificationTitle)
            .setContentText(change.notificationBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(change.notificationBody))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        val id = when (change.region) {
            Region.DOMESTIC -> NOTIFICATION_ID_DOMESTIC
            Region.GLOBAL -> NOTIFICATION_ID_GLOBAL
        }
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // 권한이 회수된 경우 조용히 무시한다.
        }
    }
}
