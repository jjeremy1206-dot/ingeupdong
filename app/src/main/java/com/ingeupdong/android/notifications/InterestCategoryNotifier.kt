package com.ingeupdong.android.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ingeupdong.android.R
import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.Region

/** 관심 카테고리 새 1위 로컬 알림. 탭하면 국내 일간 + 해당 카테고리 필터로 이동한다. */
object InterestCategoryNotifier {

    const val CHANNEL_ID = "interest_category_top"
    const val CHANNEL_NAME = "관심 카테고리 알림"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "선택한 국내 카테고리의 일간 1위가 바뀌면 알려 드려요."
        }
        manager.createNotificationChannel(channel)
    }

    /** 알림 1건을 띄운다. 카테고리마다 고유 ID 라 여러 카테고리가 동시에 바뀌면 각각 1건씩 쌓인다. */
    fun show(context: Context, change: InterestCategoryChange) {
        if (!NewTopNotifier.canPostNotifications(context)) return
        ensureChannel(context)

        val target = NotificationTarget(
            region = Region.DOMESTIC,
            period = Period.DAILY,
            videoId = change.videoId,
            category = change.category,
        )
        val hash = stableHash(change.category)
        val pendingIntent = PendingIntent.getActivity(
            context,
            2200 + (hash % 50_000),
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
        try {
            NotificationManagerCompat.from(context).notify(1300 + (hash % 50_000), notification)
        } catch (_: SecurityException) {
            // 권한이 회수된 경우 조용히 무시한다.
        }
    }

    /** 카테고리 이름에서 플랫폼·버전에 무관한 안정 해시를 만든다. */
    internal fun stableHash(value: String): Int {
        var h = 0
        for (ch in value) {
            h = 31 * h + ch.code
        }
        return h and 0x7FFFFFFF
    }
}
