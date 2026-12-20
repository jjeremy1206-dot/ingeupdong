package com.ingeupdong.android.data

/** 상단 세그먼트: 국내 | 국외 */
enum class Region(val key: String, val label: String) {
    DOMESTIC("domestic", "국내"),
    GLOBAL("global", "국외"),
}

/** 기간 필터: 주간 | 월간 | 일간 */
enum class Period(val key: String, val label: String) {
    WEEKLY("weekly", "주간"),
    MONTHLY("monthly", "월간"),
    DAILY("daily", "일간"),
}

/** 영상 구분 필터: 전체 | 일반 영상 | 쇼츠 */
enum class VideoType(val key: String, val label: String) {
    ALL("all", "전체"),
    REGULAR("regular", "일반 영상"),
    SHORTS("shorts", "쇼츠"),
}

/** 정렬 기준: 급상승순(시간당 조회수, 기본) | 조회수순(누적 조회수) */
enum class SortOrder(val key: String, val label: String) {
    RISING("rising", "급상승순"),
    VIEWS("views", "조회수순"),
}

private fun matchesType(item: RankingItem, type: VideoType): Boolean = when (type) {
    VideoType.ALL -> true
    VideoType.REGULAR -> !item.isShort
    VideoType.SHORTS -> item.isShort
}

/**
 * 현재 선택(국내/국외 · 주간/월간/일간 · 전체/일반 영상/쇼츠 · 카테고리)에 맞는 랭킹 목록을 돌려준다.
 * 기본 정렬(급상승순)은 시간당 조회수(viewsPerHour) 내림차순, 조회수순은 누적 조회수(views) 내림차순.
 * 화면에는 이 순서대로 1, 2, 3... 순위를 매긴다.
 */
fun selectRankings(
    document: RankingsDocument?,
    region: Region,
    period: Period,
    type: VideoType,
    category: String? = null,
    sortOrder: SortOrder = SortOrder.RISING,
): List<RankingItem> {
    val items = document?.regions?.get(region.key)?.periods?.get(period.key)?.items ?: return emptyList()
    val filtered = items.filter { item ->
        matchesType(item, type) && (category == null || item.category == category)
    }
    return when (sortOrder) {
        SortOrder.RISING -> {
            // viewsPerHour 가 없는 예전 데이터는 조회수순으로 자연스럽게 대체한다.
            if (filtered.any { it.viewsPerHour > 0.0 }) {
                filtered.sortedWith(
                    compareByDescending<RankingItem> { it.viewsPerHour }
                        .thenByDescending { it.views }
                        .thenBy { it.videoId },
                )
            } else {
                filtered.sortedWith(compareByDescending<RankingItem> { it.views }.thenBy { it.videoId })
            }
        }

        SortOrder.VIEWS -> filtered.sortedWith(
            compareByDescending<RankingItem> { it.views }
                .thenByDescending { it.viewsPerHour }
                .thenBy { it.videoId },
        )
    }
}

/** 현재 선택(국내/국외 · 기간 · 영상 구분)의 데이터에 있는 카테고리 목록. 항목이 많은 순서. */
fun availableCategories(
    document: RankingsDocument?,
    region: Region,
    period: Period,
    type: VideoType,
): List<String> {
    val items = document?.regions?.get(region.key)?.periods?.get(period.key)?.items ?: return emptyList()
    return items
        .asSequence()
        .filter { matchesType(it, type) }
        .map { it.category.trim() }
        .filter { it.isNotEmpty() }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key }
}

/** 선택한 국내/국외·기간의 (전체, 일반 영상, 쇼츠) 개수. */
fun countByType(document: RankingsDocument?, region: Region, period: Period): Triple<Int, Int, Int> {
    val items = document?.regions?.get(region.key)?.periods?.get(period.key)?.items ?: return Triple(0, 0, 0)
    val shorts = items.count { it.isShort }
    return Triple(items.size, items.size - shorts, shorts)
}

/** 수집 대상 채널 수 (정보 다이얼로그 표시용). */
fun channelCount(document: RankingsDocument?, region: Region): Int =
    document?.regions?.get(region.key)?.channels?.size ?: 0

/**
 * 관심 카테고리 알림 설정에 보여 줄 국내 카테고리 목록.
 * 국내 랭킹(일간·주간·월간)에 실제로 있는 카테고리를 항목이 많은 순서로 돌려준다.
 */
fun domesticCategories(document: RankingsDocument?): List<String> {
    val periods = document?.regions?.get(Region.DOMESTIC.key)?.periods ?: return emptyList()
    return periods.values
        .asSequence()
        .flatMap { it.items.asSequence() }
        .map { it.category.trim() }
        .filter { it.isNotEmpty() }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key }
}
