package com.ingeupdong.android.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class StaleDataBannerTest {

    // 기준: 2026-12-20 19:00 KST = 2026-12-20T10:00:00Z
    private val now: Instant = Instant.parse("2026-12-20T10:00:00Z")

    private fun updatedAgo(duration: Duration): String = now.minus(duration).toString()

    @Test
    fun bannerHidden_whenLessThan12Hours() {
        // 방금 갱신
        assertFalse(isDataStale(updatedAgo(Duration.ZERO), now))
        assertNull(staleDataBannerText(updatedAgo(Duration.ZERO), now))
        // 1시간 전
        assertNull(staleDataBannerText(updatedAgo(Duration.ofHours(1)), now))
        // 11시간 59분 전 → 미표시
        assertFalse(isDataStale(updatedAgo(Duration.ofHours(11).plusMinutes(59)), now))
        assertNull(staleDataBannerText(updatedAgo(Duration.ofHours(11).plusMinutes(59)), now))
        // 11시간 59분 59초 전 → 미표시
        val justUnder = Duration.ofHours(12).minusSeconds(1)
        assertFalse(isDataStale(updatedAgo(justUnder), now))
        assertNull(staleDataBannerText(updatedAgo(justUnder), now))
    }

    @Test
    fun bannerShown_at12HoursOrMore() {
        // 정확히 12시간 00분 전 → 표시 (이상)
        assertTrue(isDataStale(updatedAgo(Duration.ofHours(12)), now))
        assertEquals(
            "데이터 갱신이 늦어지고 있어요 · 마지막 갱신 12월 20일 07:00",
            staleDataBannerText(updatedAgo(Duration.ofHours(12)), now),
        )
        // 12시간 00분 01초 전 → 표시
        val justOver = Duration.ofHours(12).plusSeconds(1)
        assertTrue(isDataStale(updatedAgo(justOver), now))
        // 24시간 전 → 표시
        assertEquals(
            "데이터 갱신이 늦어지고 있어요 · 마지막 갱신 12월 19일 19:00",
            staleDataBannerText(updatedAgo(Duration.ofHours(24)), now),
        )
    }

    @Test
    fun noBanner_whenUpdatedAtMissingOrUnparseable() {
        // 누락(null / 빈 문자열 / 공백)
        assertFalse(isDataStale(null, now))
        assertFalse(isDataStale("", now))
        assertFalse(isDataStale("   ", now))
        assertNull(staleDataBannerText(null, now))
        assertNull(staleDataBannerText("", now))
        // 파싱 실패
        assertFalse(isDataStale("not-a-date", now))
        assertFalse(isDataStale("2026-12-20", now))
        assertFalse(isDataStale("2026-13-40T99:99:99Z", now))
        assertNull(staleDataBannerText("not-a-date", now))
        assertEquals("", formatLastUpdatedNoticeKr("not-a-date"))
        assertEquals("", formatLastUpdatedNoticeKr(""))
        // 미래 시각(시계 오차 등)은 오래된 데이터가 아니다
        assertFalse(isDataStale(now.plus(Duration.ofHours(1)).toString(), now))
        assertNull(staleDataBannerText(now.plus(Duration.ofHours(1)).toString(), now))
    }

    @Test
    fun bannerFormat_usesKstDateAnd24HourTime() {
        // 예시: 2026-12-20 21:00 KST = 2026-12-20T12:00:00Z
        assertEquals("12월 20일 21:00", formatLastUpdatedNoticeKr("2026-12-20T12:00:00Z"))
        // 한 자리 월·일·시·분은 0을 채우지 않고, 시·분은 두 자리로
        assertEquals("1월 5일 09:05", formatLastUpdatedNoticeKr("2026-01-05T00:05:00Z"))
        assertEquals("12월 1일 03:07", formatLastUpdatedNoticeKr("2026-11-30T18:07:00Z"))
        // KST 자정 경계(연도 넘김)
        assertEquals("1월 1일 00:30", formatLastUpdatedNoticeKr("2026-12-31T15:30:00Z"))
        // 오프셋이 붙은 ISO-8601도 같은 시각으로 해석
        assertEquals("12월 20일 21:00", formatLastUpdatedNoticeKr("2026-12-20T21:00:00+09:00"))
        // 정확한 전체 문구 예시 (brief: "데이터 갱신이 늦어지고 있어요 · 마지막 갱신 {M월 d일 HH:mm}")
        val bannerNow = Instant.parse("2026-12-21T00:00:00Z") // 12월 21일 09:00 KST
        assertEquals(
            "데이터 갱신이 늦어지고 있어요 · 마지막 갱신 12월 20일 21:00",
            staleDataBannerText("2026-12-20T12:00:00Z", bannerNow),
        )
    }

    @Test
    fun thresholdIs12Hours() {
        assertEquals(Duration.ofHours(12), STALE_DATA_THRESHOLD)
    }
}
