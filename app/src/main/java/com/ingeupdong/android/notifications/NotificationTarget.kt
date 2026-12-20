package com.ingeupdong.android.notifications

import android.content.Context
import android.content.Intent
import com.ingeupdong.android.MainActivity
import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.Region

/** 알림을 탭했을 때 열 화면 지정: 국내/국외 · 기간(일간) · 영상 ID · 카테고리 필터(관심 카테고리 알림). */
data class NotificationTarget(
    val region: Region,
    val period: Period,
    val videoId: String? = null,
    val category: String? = null,
) {
    companion object {
        const val EXTRA_REGION = "com.ingeupdong.android.extra.NAV_REGION"
        const val EXTRA_PERIOD = "com.ingeupdong.android.extra.NAV_PERIOD"
        const val EXTRA_VIDEO_ID = "com.ingeupdong.android.extra.NAV_VIDEO_ID"
        const val EXTRA_CATEGORY = "com.ingeupdong.android.extra.NAV_CATEGORY"

        /** Intent extra 값(문자열 키)에서 화면 지정을 만든다. 알 수 없는 지역이면 null. */
        fun fromKeys(
            regionKey: String?,
            periodKey: String?,
            videoId: String?,
            category: String? = null,
        ): NotificationTarget? {
            val region = Region.entries.firstOrNull { it.key == regionKey } ?: return null
            val period = Period.entries.firstOrNull { it.key == periodKey } ?: Period.DAILY
            return NotificationTarget(
                region = region,
                period = period,
                videoId = videoId?.takeIf { it.isNotBlank() },
                category = category?.trim()?.takeIf { it.isNotEmpty() },
            )
        }

        fun fromIntent(intent: Intent?): NotificationTarget? {
            intent ?: return null
            return fromKeys(
                intent.getStringExtra(EXTRA_REGION),
                intent.getStringExtra(EXTRA_PERIOD),
                intent.getStringExtra(EXTRA_VIDEO_ID),
                intent.getStringExtra(EXTRA_CATEGORY),
            )
        }

        fun intentFor(context: Context, target: NotificationTarget): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_REGION, target.region.key)
                putExtra(EXTRA_PERIOD, target.period.key)
                target.videoId?.let { putExtra(EXTRA_VIDEO_ID, it) }
                target.category?.let { putExtra(EXTRA_CATEGORY, it) }
            }
    }
}
