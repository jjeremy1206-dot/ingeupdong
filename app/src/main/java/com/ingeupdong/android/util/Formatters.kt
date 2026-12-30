package com.ingeupdong.android.util

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

val KST: ZoneId = ZoneId.of("Asia/Seoul")

/** ISO-8601 문자열(Z 또는 오프셋 포함)을 Instant 로 변환. 실패 시 null. */
fun parseInstantOrNull(iso: String): Instant? {
    if (iso.isBlank()) return null
    return try {
        Instant.parse(iso)
    } catch (e: Exception) {
        try {
            OffsetDateTime.parse(iso).toInstant()
        } catch (e2: Exception) {
            null
        }
    }
}

private fun trimOneDecimal(value: Double): String {
    val rounded = (value * 10.0).roundToLong() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else String.format(Locale.US, "%.1f", rounded)
}

/**
 * 조회수를 한국식으로 표시한다.
 *   1,840,000 -> "184만회" / 12,640,111 -> "1,264만회" / 148,448,688 -> "1.5억회" / 9,876 -> "9,876회"
 */
fun formatViewsKr(views: Long): String {
    if (views <= 0L) return "0회"
    return when {
        views >= 100_000_000L -> "${trimOneDecimal(views / 100_000_000.0)}억회"
        views >= 10_000L -> {
            val man = views / 10_000.0
            if (man >= 10.0) {
                String.format(Locale.KOREA, "%,d만회", man.roundToLong())
            } else {
                "${trimOneDecimal(man)}만회"
            }
        }
        else -> String.format(Locale.KOREA, "%,d회", views)
    }
}

/**
 * 시간당 조회수 증가 속도(급상승 지표)를 한국식으로 표시한다.
 *   15000 -> "시간당 1.5만회" / 123450 -> "시간당 12만회" / 1_234_567 -> "시간당 123만회"
 *   9800 -> "시간당 9,800회" / 150_000_000 -> "시간당 1.5억회"
 */
fun formatViewsPerHourKr(viewsPerHour: Double): String {
    if (viewsPerHour <= 0.0) return ""
    val prefix = "시간당 "
    return when {
        viewsPerHour >= 100_000_000.0 -> prefix + trimOneDecimal(viewsPerHour / 100_000_000.0) + "억회"
        viewsPerHour >= 10_000.0 -> {
            val man = viewsPerHour / 10_000.0
            prefix + if (man >= 10.0) String.format(Locale.KOREA, "%,d만회", man.roundToLong())
            else trimOneDecimal(man) + "만회"
        }

        else -> {
            val rounded = viewsPerHour.roundToLong()
            prefix + when {
                rounded >= 10_000L -> {
                    val man = rounded / 10_000.0
                    if (man >= 10.0) String.format(Locale.KOREA, "%,d만회", man.roundToLong())
                    else trimOneDecimal(man) + "만회"
                }

                rounded >= 10L -> String.format(Locale.KOREA, "%,d회", rounded)
                else -> trimOneDecimal(viewsPerHour) + "회"
            }
        }
    }
}

/** 업로드 시각을 "3일 전" 같은 상대 표기로 (오래된 영상은 "12월 3일"). */
fun formatPublishedKr(publishedAtIso: String, now: Instant = Instant.now()): String {
    val published = parseInstantOrNull(publishedAtIso) ?: return ""
    val seconds = Duration.between(published, now).seconds
    if (seconds < 60) return "방금 전"
    if (seconds < 3600) return "${seconds / 60}분 전"
    if (seconds < 86_400) return "${seconds / 3600}시간 전"
    val days = seconds / 86_400
    if (days < 7) return "${days}일 전"
    if (days < 30) return "${days / 7}주 전"
    val date = published.atZone(KST)
    return "${date.monthValue}월 ${date.dayOfMonth}일"
}

/** 갱신 시각 표시: "2026년 12월 20일 오후 5시 10분 (KST)" */
fun formatUpdatedAtKr(updatedAtIso: String): String {
    val instant = parseInstantOrNull(updatedAtIso) ?: return updatedAtIso
    val formatter = DateTimeFormatter.ofPattern("yyyy년 M월 d일 a h시 m분", Locale.KOREAN).withZone(KST)
    return formatter.format(instant)
}

/** 짧은 갱신 시각: "2026. 12. 20. 17:10 KST" */
fun formatUpdatedShortKr(updatedAtIso: String): String {
    val instant = parseInstantOrNull(updatedAtIso) ?: return ""
    val formatter = DateTimeFormatter.ofPattern("yyyy. M. d. HH:mm", Locale.KOREA).withZone(KST)
    return formatter.format(instant) + " KST"
}

/** 즐겨찾기 저장 시각 표시: "12월 30일 저장" (KST). 0 이하면 "저장됨". */
fun formatSavedAtKr(savedAtMillis: Long): String {
    if (savedAtMillis <= 0L) return "저장됨"
    val date = Instant.ofEpochMilli(savedAtMillis).atZone(KST)
    return "${date.monthValue}월 ${date.dayOfMonth}일 저장"
}

/** 영상 길이(초) -> "3:20" 또는 "1:02:03" */
fun formatDuration(seconds: Int?): String? {
    if (seconds == null || seconds < 0) return null
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}
