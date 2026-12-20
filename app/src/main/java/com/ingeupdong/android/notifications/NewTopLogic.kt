package com.ingeupdong.android.notifications

import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region

/**
 * 새 1위 알림의 비교 기준: 마지막으로 확인한 문서의 updatedAt 과 국내/국외 일간 1위 videoId.
 */
data class TopBaseline(
    val updatedAt: String,
    val domesticDailyTopId: String?,
    val globalDailyTopId: String?,
) {
    fun topId(region: Region): String? = when (region) {
        Region.DOMESTIC -> domesticDailyTopId
        Region.GLOBAL -> globalDailyTopId
    }
}

/** 1위가 바뀌어 보낼 알림 1건. */
data class NewTopChange(
    val region: Region,
    val videoId: String,
    val title: String,
    val channelName: String,
) {
    val notificationTitle: String
        get() = when (region) {
            Region.DOMESTIC -> "국내 인급동 새 1위"
            Region.GLOBAL -> "국외 인급동 새 1위"
        }

    /** 본문: 영상 제목과 채널명. */
    val notificationBody: String
        get() = listOf(title.trim(), channelName.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
}

data class TopCheckResult(
    val baseline: TopBaseline,
    val changes: List<NewTopChange> = emptyList(),
    /** 저장된 updatedAt 과 같아 아무것도 하지 않고 건너뛰었는지. */
    val skipped: Boolean = false,
    /** 기준점이 없어 이번에 처음 저장만 했는지. */
    val initialized: Boolean = false,
)

/** 국내/국외 일간 랭킹의 1위 항목. items 는 급상승순으로 정렬돼 있고 첫 항목이 1위다. */
fun topDailyItem(document: RankingsDocument, region: Region): RankingItem? =
    document.regions[region.key]?.periods?.get(Period.DAILY.key)?.items?.firstOrNull()

/** 현재 문서의 updatedAt 과 국내/국외 일간 1위 videoId 로 기준을 만든다. */
fun baselineFrom(document: RankingsDocument): TopBaseline = TopBaseline(
    updatedAt = document.updatedAt,
    domesticDailyTopId = topDailyItem(document, Region.DOMESTIC)?.videoId,
    globalDailyTopId = topDailyItem(document, Region.GLOBAL)?.videoId,
)

/**
 * 새 1위 확인 로직.
 * - 저장된 기준이 없으면(처음 켰을 때): 현재 문서로 기준만 저장하고 알림을 보내지 않는다.
 * - updatedAt 이 저장된 값과 같으면 아무것도 하지 않고 건너뛴다.
 * - updatedAt 이 바뀌었으면 국내·국외 일간 1위 videoId 를 비교해 바뀐 쪽마다 알림을 1건씩 만든다(최대 2건).
 */
fun checkForNewTop(previous: TopBaseline?, document: RankingsDocument): TopCheckResult {
    val current = baselineFrom(document)
    if (previous == null || previous.updatedAt.isBlank()) {
        return TopCheckResult(baseline = current, initialized = true)
    }
    if (previous.updatedAt == current.updatedAt) {
        return TopCheckResult(baseline = previous, skipped = true)
    }

    val changes = mutableListOf<NewTopChange>()
    for (region in listOf(Region.DOMESTIC, Region.GLOBAL)) {
        val oldId = previous.topId(region)
        val top = topDailyItem(document, region) ?: continue
        if (oldId != null && oldId != top.videoId) {
            changes += NewTopChange(
                region = region,
                videoId = top.videoId,
                title = top.title,
                channelName = top.channelName,
            )
        }
    }
    val merged = TopBaseline(
        updatedAt = current.updatedAt,
        domesticDailyTopId = current.domesticDailyTopId ?: previous.domesticDailyTopId,
        globalDailyTopId = current.globalDailyTopId ?: previous.globalDailyTopId,
    )
    return TopCheckResult(baseline = merged, changes = changes)
}
