package com.ingeupdong.android.notifications

import com.ingeupdong.android.data.PeriodData
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.RegionData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InterestCategoryLogicTest {

    private fun item(
        videoId: String,
        title: String,
        channelName: String,
        category: String,
        rank: Int = 1,
    ) = RankingItem(
        rank = rank,
        videoId = videoId,
        title = title,
        channelName = channelName,
        category = category,
        views = 1000,
    )

    private fun document(
        updatedAt: String,
        domesticDaily: List<RankingItem>,
        globalDaily: List<RankingItem> = listOf(item("GGGGGGGGGGG", "global top", "Global", "게임")),
        domesticWeekly: List<RankingItem> = emptyList(),
    ): RankingsDocument {
        val domesticPeriods = mutableMapOf(
            "daily" to PeriodData(label = "일간", windowHours = 48, items = domesticDaily),
        )
        if (domesticWeekly.isNotEmpty()) {
            domesticPeriods["weekly"] = PeriodData(label = "주간", windowHours = 168, items = domesticWeekly)
        }
        return RankingsDocument(
            updatedAt = updatedAt,
            regions = mapOf(
                "domestic" to RegionData(label = "국내", periods = domesticPeriods),
                "global" to RegionData(
                    label = "국외",
                    periods = mapOf("daily" to PeriodData(label = "일간", windowHours = 48, items = globalDaily)),
                ),
            ),
        )
    }

    private fun domesticDailyTop(category: String, videoId: String, title: String = "새 $category 영상") =
        item(videoId, title, "$category 채널", category)

    private val day = 24L * 60 * 60 * 1000

    @Test
    fun firstCheck_savesBaselineOnly_withoutNotification() {
        val doc = document(
            "2026-12-20T09:00:00Z",
            listOf(
                domesticDailyTop("게임", "GAAAAAAAAAA", title="게임 1위"),
                domesticDailyTop("음악", "MAAAAAAAAAA"),
            ),
        )
        val result = checkInterestCategories(listOf("게임"), null, doc, nowMillis = 1_000_000L)
        assertTrue(result.initialized)
        assertFalse(result.skipped)
        assertTrue(result.changes.isEmpty())
        assertEquals("2026-12-20T09:00:00Z", result.state.updatedAt)
        assertEquals("GAAAAAAAAAA", result.state.topIds["게임"])
        assertNull(result.state.topIds["음악"]) // 선택하지 않은 카테고리는 기준 없음
    }

    @Test
    fun sameUpdatedAt_skipsWithoutChanges() {
        val previous = InterestCategoryState(
            updatedAt = "2026-12-20T09:00:00Z",
            topIds = mapOf("게임" to "GAAAAAAAAAA"),
        )
        val doc = document(
            "2026-12-20T09:00:00Z",
            listOf(domesticDailyTop("게임", "GBBBBBBBBBB")),
        )
        val result = checkInterestCategories(listOf("게임"), previous, doc, nowMillis = day)
        assertTrue(result.skipped)
        assertTrue(result.changes.isEmpty())
        assertEquals("GAAAAAAAAAA", result.state.topIds["게임"])
    }

    @Test
    fun categoryTopChanged_notifiesWithCategoryTitleAndVideoChannel() {
        val previous = InterestCategoryState(
            updatedAt = "2026-12-20T09:00:00Z",
            topIds = mapOf("게임" to "GAAAAAAAAAA"),
        )
        val doc = document(
            "2026-12-20T15:00:00Z",
            listOf(
                domesticDailyTop("예능·토크", "EAAAAAAAAAA"),
                item("GBBBBBBBBBB", "역대급 신작 공개", "게임하는 채널", "게임", rank = 2),
                item("GCCCCCCCCC", "두 번째 게임 영상", "다른 채널", "게임", rank = 3),
            ),
        )
        val result = checkInterestCategories(listOf("게임"), previous, doc, nowMillis = day)
        assertFalse(result.skipped)
        assertEquals(1, result.changes.size)
        val change = result.changes.single()
        assertEquals("게임", change.category)
        assertEquals("GBBBBBBBBBB", change.videoId) // 목록에서 첫 번째 '게임' 항목이 1위
        assertEquals("게임 카테고리 새 1위", change.notificationTitle)
        assertEquals("역대급 신작 공개 · 게임하는 채널", change.notificationBody)
        assertEquals("2026-12-20T15:00:00Z", result.state.updatedAt)
        assertEquals("GBBBBBBBBBB", result.state.topIds["게임"])
        assertEquals(day, result.state.lastNotifiedAtMillis["게임"])
    }

    @Test
    fun usesOnlyDomesticDaily_notGlobalOrOtherPeriods() {
        val previous = InterestCategoryState(
            updatedAt = "2026-12-20T09:00:00Z",
            topIds = mapOf("게임" to "GAAAAAAAAAA"),
        )
        // 국외 일간 1위·국내 주간 1위는 바뀌었지만 국내 일간 '게임' 1위는 그대로 → 알림 없음
        val doc = document(
            "2026-12-20T15:00:00Z",
            domesticDaily = listOf(
                item("EAAAAAAAAAA", "예능 1위", "예능 채널", "예능·토크", rank = 1),
                item("GAAAAAAAAAA", "국내 일간 게임 1위", "게임 채널", "게임", rank = 2),
            ),
            globalDaily = listOf(item("GGGGGGGGGGG", "global new", "Global", "게임")),
            domesticWeekly = listOf(item("GWEEEEEEEEE", "주간 새 게임", "게임 채널", "게임")),
        )
        val result = checkInterestCategories(listOf("게임"), previous, doc, nowMillis = day)
        assertTrue(result.changes.isEmpty())
        assertEquals("GAAAAAAAAAA", result.state.topIds["게임"])
    }

    @Test
    fun newlySelectedCategory_savesBaselineOnly_withoutNotification() {
        val previous = InterestCategoryState(
            updatedAt = "2026-12-20T09:00:00Z",
            topIds = mapOf("게임" to "GAAAAAAAAAA"),
        )
        val doc = document(
            "2026-12-20T15:00:00Z",
            listOf(
                domesticDailyTop("게임", "GBBBBBBBBBB", title = "새 게임"),
                domesticDailyTop("음악", "MBBBBBBBBB", title = "새 음악"),
            ),
        )
        // '음악'은 직전 기준이 없다 → 저장만 하고 알림 없음. '게임'은 바뀌어서 알림 1건.
        val result = checkInterestCategories(listOf("게임", "음악"), previous, doc, nowMillis = day)
        assertEquals(1, result.changes.size)
        assertEquals("게임", result.changes.single().category)
        assertEquals("MBBBBBBBBB", result.state.topIds["음악"])
        assertEquals("GBBBBBBBBBB", result.state.topIds["게임"])
        assertNull(result.state.lastNotifiedAtMillis["음악"])
    }

    @Test
    fun missingCategoryInDocument_keepsPreviousBaseline_withoutNotification() {
        val previous = InterestCategoryState(
            updatedAt = "2026-12-20T09:00:00Z",
            topIds = mapOf("게임" to "GAAAAAAAAAA"),
        )
        val doc = document(
            "2026-12-20T15:00:00Z",
            listOf(item("EAAAAAAAAAA", "예능만 있음", "예능 채널", "예능·토크")),
        )
        val result = checkInterestCategories(listOf("게임"), previous, doc, nowMillis = day)
        assertTrue(result.changes.isEmpty())
        assertEquals("GAAAAAAAAAA", result.state.topIds["게임"])
    }

    @Test
    fun spamGuard_sameCategoryAtMostOncePer24Hours() {
        val previous = InterestCategoryState(
            updatedAt = "2026-12-20T09:00:00Z",
            topIds = mapOf("게임" to "GAAAAAAAAAA"),
        )
        val now1 = 1_000_000_000_000L
        val doc1 = document("2026-12-20T15:00:00Z", listOf(domesticDailyTop("게임", "GBBBBBBBBBB")))
        val first = checkInterestCategories(listOf("게임"), previous, doc1, nowMillis = now1)
        assertEquals(1, first.changes.size)
        assertEquals(now1, first.state.lastNotifiedAtMillis["게임"])

        // 6시간 뒤 다시 1위가 바뀌어도 하루 1건 제한으로 알림 없음 (기준 1위는 갱신)
        val doc2 = document("2026-12-20T21:00:00Z", listOf(domesticDailyTop("게임", "GCCCCCCCCC")))
        val second = checkInterestCategories(listOf("게임"), first.state, doc2, nowMillis = now1 + 6 * 3600_000L)
        assertTrue(second.changes.isEmpty())
        assertEquals("GCCCCCCCCC", second.state.topIds["게임"])
        assertEquals(now1, second.state.lastNotifiedAtMillis["게임"])

        // 아직 24시간이 지나지 않은(23시간 59분) 새 변경도 막힌다
        val doc3 = document("2026-12-21T03:00:00Z", listOf(domesticDailyTop("게임", "GDDDDDDDDD")))
        val third = checkInterestCategories(
            listOf("게임"), second.state, doc3, nowMillis = now1 + day - 60_000L,
        )
        assertTrue(third.changes.isEmpty())

        // 24시간이 지나면 다시 알림
        val doc4 = document("2026-12-21T09:00:00Z", listOf(domesticDailyTop("게임", "GEEEEEEEEE")))
        val fourth = checkInterestCategories(
            listOf("게임"), third.state, doc4, nowMillis = now1 + day + 1_000L,
        )
        assertEquals(1, fourth.changes.size)
        assertEquals("GEEEEEEEEE", fourth.changes.single().videoId)
        assertEquals(now1 + day + 1_000L, fourth.state.lastNotifiedAtMillis["게임"])
    }

    @Test
    fun spamGuard_maxThreeNotificationsWhenManyCategoriesChangeTogether() {
        val cats = listOf("게임", "음악", "영화", "드라마")
        val previous = InterestCategoryState(
            updatedAt = "2026-12-20T09:00:00Z",
            topIds = cats.associateWith { "OLD${it}000000" },
        )
        val doc = document(
            "2026-12-20T15:00:00Z",
            cats.mapIndexed { i, c -> domesticDailyTop(c, "NEW${c}000000$i", title = "$c 새 1위") },
        )
        val result = checkInterestCategories(cats, previous, doc, nowMillis = day)
        // 여러 카테고리가 동시에 바뀌어도 전체 합쳐 최대 3건
        assertEquals(3, result.changes.size)
        assertEquals(listOf("게임", "음악", "영화"), result.changes.map { it.category })
        // 네 번째 카테고리도 기준 1위는 갱신되지만 알림·마지막 알림 시각은 없다
        assertEquals("NEW드라마0000003", result.state.topIds["드라마"])
        assertNull(result.state.lastNotifiedAtMillis["드라마"])
        // 알림을 보낸 카테고리는 각각 1건씩
        assertEquals(setOf("게임", "음악", "영화"), result.state.lastNotifiedAtMillis.keys)
    }

    @Test
    fun emptySelection_returnsEmptyState() {
        val doc = document("2026-12-20T09:00:00Z", listOf(domesticDailyTop("게임", "GAAAAAAAAAA")))
        val result = checkInterestCategories(emptyList(), null, doc, nowMillis = day)
        assertTrue(result.changes.isEmpty())
        assertTrue(result.state.topIds.isEmpty())
    }

    @Test
    fun interestNotificationTarget_carriesDomesticDailyAndCategory() {
        val target = NotificationTarget(
            region = com.ingeupdong.android.data.Region.DOMESTIC,
            period = com.ingeupdong.android.data.Period.DAILY,
            videoId = "GBBBBBBBBBB",
            category = "게임",
        )
        assertEquals("게임", target.category)
    }
}
