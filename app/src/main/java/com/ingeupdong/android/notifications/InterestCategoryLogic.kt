package com.ingeupdong.android.notifications

import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region

/** 카테고리당 알림 최소 간격: 하루(24시간)에 최대 1건. */
const val INTEREST_CATEGORY_COOLDOWN_MILLIS: Long = 24L * 60 * 60 * 1000

/** 한 번 확인에서 여러 카테고리가 동시에 바뀌어도 전체 합쳐 최대 3건. */
const val INTEREST_CATEGORY_MAX_NOTIFICATIONS: Int = 3

/**
 * 관심 카테고리 알림의 저장 상태.
 * - updatedAt: 마지막으로 확인한 문서의 updatedAt (같으면 스킵)
 * - topIds: 카테고리별 국내 일간 1위 videoId 기준값
 * - lastNotifiedAtMillis: 카테고리별 마지막 알림 시각 (하루 1건 스팸 방지)
 */
data class InterestCategoryState(
    val updatedAt: String = "",
    val topIds: Map<String, String> = emptyMap(),
    val lastNotifiedAtMillis: Map<String, Long> = emptyMap(),
)

/** 관심 카테고리 새 1위 알림 1건. */
data class InterestCategoryChange(
    val category: String,
    val videoId: String,
    val title: String,
    val channelName: String,
) {
    val notificationTitle: String
        get() = "$category 카테고리 새 1위"

    /** 본문: 영상 제목 · 채널명. */
    val notificationBody: String
        get() = listOf(title.trim(), channelName.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
}

data class InterestCategoryCheckResult(
    val state: InterestCategoryState,
    val changes: List<InterestCategoryChange> = emptyList(),
    /** 저장된 updatedAt 과 같아 아무것도 하지 않고 건너뛰었는지. */
    val skipped: Boolean = false,
    /** 기준값이 없어 이번에 처음 저장만 했는지. */
    val initialized: Boolean = false,
)

/** 국내 일간 랭킹(급상승순)에서 해당 카테고리의 첫 항목 = 카테고리 1위. 국외는 제외. */
fun domesticDailyTopForCategory(document: RankingsDocument, category: String): RankingItem? {
    val target = category.trim()
    if (target.isEmpty()) return null
    return document.regions[Region.DOMESTIC.key]
        ?.periods?.get(Period.DAILY.key)
        ?.items
        ?.firstOrNull { it.category.trim() == target }
}

/** 지금 문서로 선택한 카테고리들의 기준(updatedAt·카테고리별 1위 videoId)만 만든다(알림 시각 없음). */
fun interestBaselineFrom(document: RankingsDocument, categories: Collection<String>): InterestCategoryState {
    val topIds = LinkedHashMap<String, String>()
    for (category in categories.map { it.trim() }.filter { it.isNotEmpty() }.distinct()) {
        val top = domesticDailyTopForCategory(document, category) ?: continue
        topIds[category] = top.videoId
    }
    return InterestCategoryState(updatedAt = document.updatedAt, topIds = topIds)
}

/**
 * 관심 카테고리 새 1위 확인 로직.
 * - 선택한 카테고리마다 국내 일간 목록에서 해당 카테고리 1위 videoId 를 저장값과 비교한다.
 * - 처음 켰을 때(저장 기준 없음) 또는 새로 켠 카테고리(기준 없음): 기준만 저장하고 알림 없음.
 * - updatedAt 이 저장된 값과 같으면 아무것도 하지 않고 건너뛴다.
 * - 1위가 바뀌었으면 카테고리마다 알림 1건:
 *   제목 "{카테고리} 카테고리 새 1위", 본문 "영상 제목 · 채널명".
 * - 스팸 방지: 카테고리당 cooldownMillis(24시간) 동안 최대 1건,
 *   한 번 확인에서 전체 합쳐 maxNotifications(3건)까지.
 *   (알림을 보내지 않은 변경도 기준 1위 videoId 는 갱신해 같은 변경을 반복 알리지 않는다.)
 */
fun checkInterestCategories(
    selectedCategories: Collection<String>,
    previous: InterestCategoryState?,
    document: RankingsDocument,
    nowMillis: Long,
    cooldownMillis: Long = INTEREST_CATEGORY_COOLDOWN_MILLIS,
    maxNotifications: Int = INTEREST_CATEGORY_MAX_NOTIFICATIONS,
): InterestCategoryCheckResult {
    val selected = selectedCategories.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (selected.isEmpty()) {
        return InterestCategoryCheckResult(InterestCategoryState(), initialized = false)
    }
    if (previous == null || previous.updatedAt.isBlank()) {
        return InterestCategoryCheckResult(
            state = interestBaselineFrom(document, selected),
            initialized = true,
        )
    }
    if (previous.updatedAt == document.updatedAt) {
        return InterestCategoryCheckResult(
            state = InterestCategoryState(
                updatedAt = previous.updatedAt,
                topIds = previous.topIds.filterKeys { it in selected },
                lastNotifiedAtMillis = previous.lastNotifiedAtMillis.filterKeys { it in selected },
            ),
            skipped = true,
        )
    }

    val topIds = LinkedHashMap<String, String>()
    val lastNotified = LinkedHashMap<String, Long>()
    val changes = mutableListOf<InterestCategoryChange>()
    for (category in selected) {
        val previousNotifiedAt = previous.lastNotifiedAtMillis[category]
        if (previousNotifiedAt != null) lastNotified[category] = previousNotifiedAt
        val oldTop = previous.topIds[category]
        val top = domesticDailyTopForCategory(document, category)
        if (top == null) {
            // 이번 문서에 해당 카테고리 항목이 없으면 직전 기준 유지, 알림 없음
            if (!oldTop.isNullOrBlank()) topIds[category] = oldTop
            continue
        }
        topIds[category] = top.videoId
        if (oldTop.isNullOrBlank()) {
            // 이 카테고리의 첫 기준: 저장만 하고 알림 없음
            continue
        }
        if (oldTop == top.videoId) continue
        // 1위가 바뀜 — 스팸 방지: 카테고리당 24시간 1건, 전체 최대 3건
        if (previousNotifiedAt != null && nowMillis - previousNotifiedAt < cooldownMillis) continue
        if (changes.size >= maxNotifications) continue
        changes += InterestCategoryChange(
            category = category,
            videoId = top.videoId,
            title = top.title,
            channelName = top.channelName,
        )
        lastNotified[category] = nowMillis
    }
    return InterestCategoryCheckResult(
        state = InterestCategoryState(
            updatedAt = document.updatedAt,
            topIds = topIds,
            lastNotifiedAtMillis = lastNotified,
        ),
        changes = changes,
    )
}
