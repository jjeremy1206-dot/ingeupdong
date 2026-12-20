package com.ingeupdong.android.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class FormattersTest {

    @Test
    fun formatViewsKr_coversKoreanUnits() {
        assertEquals("184만회", formatViewsKr(1_840_000))
        assertEquals("1,264만회", formatViewsKr(12_640_111))
        assertEquals("23만회", formatViewsKr(232_923))
        assertEquals("4,087만회", formatViewsKr(40_872_659))
        assertEquals("1.5억회", formatViewsKr(148_448_688))
        assertEquals("1.3억회", formatViewsKr(130_000_000))
        assertEquals("1.2만회", formatViewsKr(12_000))
        assertEquals("9,876회", formatViewsKr(9_876))
        assertEquals("0회", formatViewsKr(0))
    }

    @Test
    fun formatViewsPerHourKr_coversUnits() {
        assertEquals("시간당 1.5만회", formatViewsPerHourKr(15_000.0))
        assertEquals("시간당 12만회", formatViewsPerHourKr(123_450.0))
        assertEquals("시간당 123만회", formatViewsPerHourKr(1_234_567.0))
        assertEquals("시간당 1만회", formatViewsPerHourKr(10_000.0))
        assertEquals("시간당 9,800회", formatViewsPerHourKr(9_800.0))
        assertEquals("시간당 9,999회", formatViewsPerHourKr(9_999.0))
        assertEquals("시간당 500회", formatViewsPerHourKr(500.0))
        assertEquals("시간당 1.5억회", formatViewsPerHourKr(150_000_000.0))
        assertEquals("시간당 0.5회", formatViewsPerHourKr(0.5))
        assertEquals("", formatViewsPerHourKr(0.0))
        assertEquals("", formatViewsPerHourKr(-1.0))
    }

    @Test
    fun formatPublishedKr_relativeAndDate() {
        val now = Instant.parse("2026-12-20T08:00:00Z")
        assertEquals("방금 전", formatPublishedKr("2026-12-20T07:59:30Z", now))
        assertEquals("15분 전", formatPublishedKr("2026-12-20T07:45:00Z", now))
        assertEquals("5시간 전", formatPublishedKr("2026-12-20T03:00:00Z", now))
        assertEquals("3일 전", formatPublishedKr("2026-12-17T08:00:00Z", now))
        assertEquals("1주 전", formatPublishedKr("2026-12-10T08:00:00Z", now))
        assertEquals("11월 1일", formatPublishedKr("2026-11-01T08:00:00Z", now))
        assertEquals("", formatPublishedKr("not-a-date", now))
    }

    @Test
    fun formatUpdatedAtKr_kst() {
        assertEquals(
            "2026년 12월 20일 오후 5시 10분",
            formatUpdatedAtKr("2026-12-20T08:10:06Z"),
        )
        assertEquals("2026. 12. 20. 17:10 KST", formatUpdatedShortKr("2026-12-20T08:10:06Z"))
    }

    @Test
    fun formatDuration_handlesMinutesAndHours() {
        assertEquals("3:20", formatDuration(200))
        assertEquals("1:02:03", formatDuration(3723))
        assertEquals("0:42", formatDuration(42))
        assertNull(formatDuration(null))
        assertNull(formatDuration(-1))
    }

    @Test
    fun parseInstantOrNull_acceptsZAndOffset() {
        assertEquals(Instant.parse("2026-12-20T08:00:00Z"), parseInstantOrNull("2026-12-20T08:00:00Z"))
        assertEquals(Instant.parse("2026-12-20T08:00:00Z"), parseInstantOrNull("2026-12-20T17:00:00+09:00"))
        assertNull(parseInstantOrNull(""))
    }
}
