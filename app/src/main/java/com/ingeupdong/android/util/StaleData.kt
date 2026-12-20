package com.ingeupdong.android.util

import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 데이터 갱신이 이만큼 이상 늦어지면 목록 상단에 안내 배너를 표시한다. */
val STALE_DATA_THRESHOLD: Duration = Duration.ofHours(12)

/**
 * 배너에 쓰는 마지막 갱신 시각: "12월 20일 21:00" (Asia/Seoul, 24시간제).
 * ISO-8601 파싱에 실패하면 빈 문자열.
 */
fun formatLastUpdatedNoticeKr(updatedAtIso: String): String {
    val instant = parseInstantOrNull(updatedAtIso) ?: return ""
    val formatter = DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.KOREA).withZone(KST)
    return formatter.format(instant)
}

/**
 * `updatedAt`(ISO-8601)이 [now]보다 12시간 이상 오래됐는지.
 * 파싱에 실패하거나 값이 비어 있으면 오래된 것으로 판단할 수 없으므로 false.
 */
fun isDataStale(updatedAtIso: String?, now: Instant = Instant.now()): Boolean {
    if (updatedAtIso.isNullOrBlank()) return false
    val updated = parseInstantOrNull(updatedAtIso) ?: return false
    return Duration.between(updated, now) >= STALE_DATA_THRESHOLD
}

/**
 * 목록 상단의 얇은 안내 배너 문구.
 * 갱신이 12시간 이상 늦어졌을 때만 "데이터 갱신이 늦어지고 있어요 · 마지막 갱신 12월 20일 21:00"
 * 형식의 문자열을 돌려주고, 12시간 미만이거나 파싱 실패·누락이면 null(배너 미표시).
 */
fun staleDataBannerText(updatedAtIso: String?, now: Instant = Instant.now()): String? {
    if (!isDataStale(updatedAtIso, now)) return null
    val lastUpdated = formatLastUpdatedNoticeKr(updatedAtIso!!)
    if (lastUpdated.isEmpty()) return null
    return "데이터 갱신이 늦어지고 있어요 · 마지막 갱신 $lastUpdated"
}
