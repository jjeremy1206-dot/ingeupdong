package com.ingeupdong.android.notifications

import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.PeriodData
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region
import com.ingeupdong.android.data.RegionData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewTopLogicTest {

    private fun item(
        videoId: String,
        title: String,
        channelName: String,
        rank: Int = 1,
    ) = RankingItem(
        rank = rank,
        videoId = videoId,
        title = title,
        channelName = channelName,
        views = 1000,
    )

    private fun document(
        updatedAt: String,
        domesticDaily: List<RankingItem>,
        globalDaily: List<RankingItem>,
    ): RankingsDocument {
        val regions = mapOf(
            "domestic" to RegionData(
                label = "국내",
                periods = mapOf("daily" to PeriodData(label = "일간", windowHours = 48, items = domesticDaily)),
            ),
            "global" to RegionData(
                label = "국외",
                periods = mapOf("daily" to PeriodData(label = "일간", windowHours = 48, items = globalDaily)),
            ),
        )
        return RankingsDocument(updatedAt = updatedAt, regions = regions)
    }

    private fun sampleDoc(
        updatedAt: String,
        domesticTop: RankingItem = item("AAAAAAAAAAA", "국내 새 1위 영상", "국내 채널"),
        globalTop: RankingItem = item("GGGGGGGGGGG", "Global top video", "Global Channel"),
    ) = document(updatedAt, listOf(domesticTop), listOf(globalTop))

    @Test
    fun firstCheck_savesBaselineWithoutNotification() {
        val doc = sampleDoc("2026-12-20T09:00:00Z")
        val result = checkForNewTop(null, doc)
        assertTrue(result.initialized)
        assertFalse(result.skipped)
        assertTrue(result.changes.isEmpty())
        assertEquals("2026-12-20T09:00:00Z", result.baseline.updatedAt)
        assertEquals("AAAAAAAAAAA", result.baseline.domesticDailyTopId)
        assertEquals("GGGGGGGGGGG", result.baseline.globalDailyTopId)
    }

    @Test
    fun blankUpdatedBaseline_isTreatedAsFirstCheck() {
        val previous = TopBaseline(
            updatedAt = "",
            domesticDailyTopId = "AAAAAAAAAAA",
            globalDailyTopId = "GGGGGGGGGGG",
        )
        val result = checkForNewTop(previous, sampleDoc("2026-12-20T09:00:00Z"))
        assertTrue(result.initialized)
        assertTrue(result.changes.isEmpty())
    }

    @Test
    fun sameUpdatedAt_skipsWithoutChanges() {
        val previous = TopBaseline("2026-12-20T09:00:00Z", "AAAAAAAAAAA", "GGGGGGGGGGG")
        // updatedAt 이 같으면 1위 항목이 달라도 아무것도 하지 않고 건너뛴다.
        val doc = sampleDoc(
            "2026-12-20T09:00:00Z",
            domesticTop = item("BBBBBBBBBBB", "바뀐 국내 1위", "국내 채널"),
            globalTop = item("HHHHHHHHHHH", "Changed global top", "Global Channel"),
        )
        val result = checkForNewTop(previous, doc)
        assertTrue(result.skipped)
        assertTrue(result.changes.isEmpty())
        assertEquals(previous, result.baseline)
    }

    @Test
    fun domesticTopChanged_notifiesWithTitleAndChannel() {
        val previous = TopBaseline("2026-12-20T09:00:00Z", "AAAAAAAAAAA", "GGGGGGGGGGG")
        val doc = sampleDoc(
            "2026-12-20T15:00:00Z",
            domesticTop = item("BBBBBBBBBBB", "국내 급상승 영상", "뜬뜬"),
        )
        val result = checkForNewTop(previous, doc)
        assertFalse(result.skipped)
        assertEquals(1, result.changes.size)
        val change = result.changes.single()
        assertEquals(Region.DOMESTIC, change.region)
        assertEquals("BBBBBBBBBBB", change.videoId)
        assertEquals("국내 인급동 새 1위", change.notificationTitle)
        assertEquals("국내 급상승 영상 · 뜬뜬", change.notificationBody)
        assertEquals("2026-12-20T15:00:00Z", result.baseline.updatedAt)
        assertEquals("BBBBBBBBBBB", result.baseline.domesticDailyTopId)
        // 국외는 그대로다
        assertEquals("GGGGGGGGGGG", result.baseline.globalDailyTopId)
    }

    @Test
    fun globalTopChanged_usesGlobalTitle() {
        val previous = TopBaseline("2026-12-20T09:00:00Z", "AAAAAAAAAAA", "GGGGGGGGGGG")
        val doc = sampleDoc(
            "2026-12-20T15:00:00Z",
            globalTop = item("HHHHHHHHHHH", "MrBeast New Video", "MrBeast"),
        )
        val result = checkForNewTop(previous, doc)
        assertEquals(1, result.changes.size)
        val change = result.changes.single()
        assertEquals(Region.GLOBAL, change.region)
        assertEquals("국외 인급동 새 1위", change.notificationTitle)
        assertEquals("MrBeast New Video · MrBeast", change.notificationBody)
        assertEquals("HHHHHHHHHHH", result.baseline.globalDailyTopId)
    }

    @Test
    fun bothTopsChanged_makesTwoNotificationsMax() {
        val previous = TopBaseline("2026-12-20T09:00:00Z", "AAAAAAAAAAA", "GGGGGGGGGGG")
        val doc = sampleDoc(
            "2026-12-20T15:00:00Z",
            domesticTop = item("BBBBBBBBBBB", "국내 새 1위", "국내 채널"),
            globalTop = item("HHHHHHHHHHH", "Global new top", "Global Channel"),
        )
        val result = checkForNewTop(previous, doc)
        assertEquals(2, result.changes.size)
        assertEquals(
            listOf("국내 인급동 새 1위", "국외 인급동 새 1위"),
            result.changes.map { it.notificationTitle },
        )
        assertEquals(listOf(Region.DOMESTIC, Region.GLOBAL), result.changes.map { it.region })
    }

    @Test
    fun updatedAtChangedButTopSame_noNotification_updatesBaseline() {
        val previous = TopBaseline("2026-12-20T09:00:00Z", "AAAAAAAAAAA", "GGGGGGGGGGG")
        val doc = sampleDoc("2026-12-20T15:00:00Z")
        val result = checkForNewTop(previous, doc)
        assertTrue(result.changes.isEmpty())
        assertEquals("2026-12-20T15:00:00Z", result.baseline.updatedAt)
        assertEquals("AAAAAAAAAAA", result.baseline.domesticDailyTopId)
        assertEquals("GGGGGGGGGGG", result.baseline.globalDailyTopId)
    }

    @Test
    fun missingDailyRegion_keepsPreviousIdAndDoesNotNotify() {
        val previous = TopBaseline("2026-12-20T09:00:00Z", "AAAAAAAAAAA", "GGGGGGGGGGG")
        val doc = document("2026-12-20T15:00:00Z", domesticDaily = emptyList(), globalDaily = emptyList())
        val result = checkForNewTop(previous, doc)
        assertTrue(result.changes.isEmpty())
        assertEquals("AAAAAAAAAAA", result.baseline.domesticDailyTopId)
        assertEquals("GGGGGGGGGGG", result.baseline.globalDailyTopId)
        assertEquals("2026-12-20T15:00:00Z", result.baseline.updatedAt)
    }

    @Test
    fun firstTopAfterBaselineWithMissingId_isSavedWithoutNotification() {
        // 기준에 id 가 없던 지역(예: 이전 문서에 일간 항목이 없었음)은 알림 대신 기준만 채운다.
        val previous = TopBaseline("2026-12-20T09:00:00Z", null, "GGGGGGGGGGG")
        val doc = sampleDoc("2026-12-20T15:00:00Z")
        val result = checkForNewTop(previous, doc)
        assertTrue(result.changes.isEmpty())
        assertEquals("AAAAAAAAAAA", result.baseline.domesticDailyTopId)
    }

    @Test
    fun topDailyItem_usesFirstItemOfDailyPeriod() {
        val doc = document(
            "2026-12-20T09:00:00Z",
            domesticDaily = listOf(
                item("AAAAAAAAAAA", "1위 제목", "1위 채널", rank = 1),
                item("BBBBBBBBBBB", "2위 제목", "2위 채널", rank = 2),
            ),
            globalDaily = listOf(item("GGGGGGGGGGG", "top", "channel", rank = 1)),
        )
        assertEquals("AAAAAAAAAAA", topDailyItem(doc, Region.DOMESTIC)?.videoId)
        assertEquals("GGGGGGGGGGG", topDailyItem(doc, Region.GLOBAL)?.videoId)
        val baseline = baselineFrom(doc)
        assertEquals("AAAAAAAAAAA", baseline.domesticDailyTopId)
        assertEquals("2026-12-20T09:00:00Z", baseline.updatedAt)
    }

    @Test
    fun notificationTarget_keysMapToRegionAndDailyPeriod() {
        val domestic = NotificationTarget.fromKeys("domestic", "daily", "AAAAAAAAAAA")
        assertNotNull(domestic)
        assertEquals(Region.DOMESTIC, domestic!!.region)
        assertEquals(Period.DAILY, domestic.period)
        assertEquals("AAAAAAAAAAA", domestic.videoId)

        val global = NotificationTarget.fromKeys("global", "daily", null)
        assertNotNull(global)
        assertEquals(Region.GLOBAL, global!!.region)
        assertEquals(Period.DAILY, global.period)

        // 기간 키가 없으면 일간으로 기본
        val fallbackPeriod = NotificationTarget.fromKeys("domestic", null, "AAAAAAAAAAA")
        assertEquals(Period.DAILY, fallbackPeriod!!.period)

        // 알 수 없는 지역이면 null
        assertNull(NotificationTarget.fromKeys("unknown", "daily", "AAAAAAAAAAA"))
        assertNull(NotificationTarget.fromKeys(null, "daily", "AAAAAAAAAAA"))

        // 관심 카테고리 알림 목적지: 국내 일간 + 카테고리 필터
        val interest = NotificationTarget.fromKeys("domestic", "daily", "GBBBBBBBBBB", "게임")
        assertNotNull(interest)
        assertEquals(Region.DOMESTIC, interest!!.region)
        assertEquals(Period.DAILY, interest.period)
        assertEquals("GBBBBBBBBBB", interest.videoId)
        assertEquals("게임", interest.category)
        // 카테고리 없는 새 1위 알림은 category null
        assertNull(domestic!!.category)
        // 빈 카테고리는 null 로 정리
        val blankCat = NotificationTarget.fromKeys("domestic", "daily", null, "  ")
        assertNull(blankCat!!.category)
    }
}
