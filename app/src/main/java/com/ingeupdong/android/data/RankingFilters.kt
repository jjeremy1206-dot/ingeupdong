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
 * 검색 결과 하나가 어느 랭킹 목록(국내/국외 · 일간/주간/월간 · 순위 · 일반/쇼츠)에 올라 있었는지 나타낸다.
 * 카드에 "국내 일간 2위" 같은 뱃지로 표시한다.
 */
data class SearchOccurrence(
    val region: Region,
    val period: Period,
    val rank: Int,
    val isShort: Boolean,
) {
    /** 예: "국내 일간 2위", 쇼츠면 "국내 주간 3위 · 쇼츠" */
    val label: String
        get() = "${region.label} ${period.label} ${rank}위" + if (isShort) " · 쇼츠" else ""
}

/**
 * 앱 내 검색 결과 한 건. 영상 하나(videoId)가 여러 기간·지역 랭킹에 동시에 있어도
 * 한 건으로 합치고, 어느 목록에 몇 위로 있었는지는 [occurrences] 에 모두 담는다.
 */
data class RankingSearchHit(
    val item: RankingItem,
    val occurrences: List<SearchOccurrence>,
    /** 영상 제목에서 검색어가 일치했는지(아니면 채널명에서 일치). */
    val titleMatched: Boolean,
) {
    /** occurrences 중 가장 높은(숫자가 작은) 순위. */
    val bestRank: Int get() = occurrences.minOfOrNull { it.rank } ?: Int.MAX_VALUE

    /** 카드에 붙일 뱃지 문구 목록. 예: ["국내 일간 2위", "국내 주간 2위"] */
    val badgeLabels: List<String> get() = occurrences.map { it.label }
}

/**
 * 수집된 전체 랭킹 데이터(국내/국외 · 주간/월간/일간 · 일반/쇼츠)에서
 * 영상 제목(title)과 채널명(channelName)으로 검색한다.
 *
 * - 검색어는 앞뒤 공백을 제거하고 대소문자를 무시한다.
 * - 빈 검색어(공백만)이면 빈 목록을 돌려준다.
 * - 같은 videoId 가 여러 목록에 있어도 한 번만 돌려주고, 나온 목록은 [RankingSearchHit.occurrences] 에 모은다.
 * - 정렬: 영상 제목에서 일치한 항목을 먼저, 그다음 가장 높은 순위(작을수록 위), 조회수(많을수록), videoId 순.
 */
fun searchRankings(document: RankingsDocument?, query: String): List<RankingSearchHit> {
    val q = query.trim()
    if (q.isEmpty() || document == null) return emptyList()

    val occurrencesByVideo = LinkedHashMap<String, MutableList<SearchOccurrence>>()
    val itemByVideo = HashMap<String, RankingItem>()
    val titleMatched = HashMap<String, Boolean>()

    for (region in Region.entries) {
        val periods = document.regions[region.key]?.periods ?: continue
        for (period in Period.entries) {
            val items = periods[period.key]?.items ?: continue
            // 데이터 순서는 이미 급상승순(rank 1..N)이지만, 안전하게 rank 오름차순으로 훑는다.
            val ordered = if (items.all { it.rank > 0 }) items.sortedBy { it.rank } else items
            ordered.forEachIndexed { index, item ->
                if (item.videoId.isBlank()) return@forEachIndexed
                val titleMatch = item.title.contains(q, ignoreCase = true)
                val channelMatch = item.channelName.contains(q, ignoreCase = true)
                if (!titleMatch && !channelMatch) return@forEachIndexed
                val rank = if (item.rank > 0) item.rank else index + 1
                val list = occurrencesByVideo.getOrPut(item.videoId) { mutableListOf() }
                // 같은 (지역·기간) 목록에 같은 영상이 두 번 나오는 일은 없지만, 있으면 한 번만 기록한다.
                if (list.none { it.region == region && it.period == period }) {
                    list.add(SearchOccurrence(region, period, rank, item.isShort))
                }
                if (itemByVideo[item.videoId] == null) {
                    itemByVideo[item.videoId] = item
                }
                titleMatched[item.videoId] = (titleMatched[item.videoId] ?: false) || titleMatch
            }
        }
    }

    return occurrencesByVideo.map { (videoId, occurrences) ->
        val item = itemByVideo.getValue(videoId)
        RankingSearchHit(
            item = item,
            occurrences = occurrences.sortedWith(
                compareBy<SearchOccurrence> { it.region.ordinal }
                    .thenBy { it.period.ordinal }
                    .thenBy { it.rank },
            ),
            titleMatched = titleMatched[videoId] == true,
        )
    }.sortedWith(
        compareByDescending<RankingSearchHit> { it.titleMatched }
            .thenBy { it.bestRank }
            .thenByDescending { it.item.views }
            .thenBy { it.item.videoId },
    )
}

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
