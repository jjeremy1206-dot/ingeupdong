package com.ingeupdong.android.data

/**
 * 카드의 순위 변동 표시.
 * 값은 항상 수집 시점의 급상승순 전체 순위(지역·기간·형식별 직전 수집본 대비) 기준이며,
 * 조회수순 전환이나 카테고리 필터에서도 다시 계산하지 않는다.
 */
sealed interface RankChange {
    data class Up(val amount: Int) : RankChange
    data class Down(val amount: Int) : RankChange
    data object Same : RankChange
    data object New : RankChange

    /** 변동 정보가 없는 예전 데이터. */
    data object Unknown : RankChange
}

fun rankChangeOf(item: RankingItem): RankChange {
    if (item.isNewEntry) return RankChange.New
    val delta = item.rankDelta ?: return RankChange.Unknown
    return when {
        delta > 0 -> RankChange.Up(delta)
        delta < 0 -> RankChange.Down(-delta)
        else -> RankChange.Same
    }
}

/** 배지 문구: 상승 "▲3", 하락 "▼2", 동일 "–", 신규 진입 "NEW". 정보가 없으면 null. */
fun rankChangeLabel(item: RankingItem): String? = when (val change = rankChangeOf(item)) {
    is RankChange.Up -> "▲${change.amount}"
    is RankChange.Down -> "▼${change.amount}"
    RankChange.Same -> "–"
    RankChange.New -> "NEW"
    RankChange.Unknown -> null
}
