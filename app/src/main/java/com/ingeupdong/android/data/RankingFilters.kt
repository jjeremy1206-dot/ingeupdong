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

/**
 * 현재 선택(국내/국외 · 주간/월간/일간 · 전체/일반 영상/쇼츠)에 맞는 랭킹 목록을 돌려준다.
 * 목록은 이미 조회수 내림차순으로 정렬돼 있고, 화면에는 이 순서대로 1, 2, 3... 순위를 매긴다.
 */
fun selectRankings(
    document: RankingsDocument?,
    region: Region,
    period: Period,
    type: VideoType,
): List<RankingItem> {
    val items = document?.regions?.get(region.key)?.periods?.get(period.key)?.items ?: return emptyList()
    return when (type) {
        VideoType.ALL -> items
        VideoType.REGULAR -> items.filter { !it.isShort }
        VideoType.SHORTS -> items.filter { it.isShort }
    }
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
