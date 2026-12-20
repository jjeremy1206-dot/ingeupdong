package com.ingeupdong.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RankChangeTest {

    private fun item(
        rank: Int = 5,
        previousRank: Int? = null,
        rankDelta: Int? = null,
        isNewEntry: Boolean = false,
    ) = RankingItem(
        rank = rank,
        previousRank = previousRank,
        rankDelta = rankDelta,
        isNewEntry = isNewEntry,
        videoId = "AAAAAAAAAAA",
        title = "제목",
    )

    @Test
    fun up_showsRedTriangleAndAmount() {
        val item = item(rank = 3, previousRank = 6, rankDelta = 3)
        assertEquals(RankChange.Up(3), rankChangeOf(item))
        assertEquals("▲3", rankChangeLabel(item))
    }

    @Test
    fun down_showsBlueTriangleAndAmount() {
        val item = item(rank = 5, previousRank = 3, rankDelta = -2)
        assertEquals(RankChange.Down(2), rankChangeOf(item))
        assertEquals("▼2", rankChangeLabel(item))
    }

    @Test
    fun same_showsDash() {
        val item = item(rank = 5, previousRank = 5, rankDelta = 0)
        assertEquals(RankChange.Same, rankChangeOf(item))
        assertEquals("–", rankChangeLabel(item))
    }

    @Test
    fun newEntry_showsNewBadge() {
        val item = item(rank = 1, previousRank = null, rankDelta = null, isNewEntry = true)
        assertEquals(RankChange.New, rankChangeOf(item))
        assertEquals("NEW", rankChangeLabel(item))
    }

    @Test
    fun legacyDataWithoutChangeFields_showsNothing() {
        val item = item(rank = 5, previousRank = null, rankDelta = null, isNewEntry = false)
        assertEquals(RankChange.Unknown, rankChangeOf(item))
        assertNull(rankChangeLabel(item))
    }

    @Test
    fun rankChangeLabel_doesNotDependOnFilterOrSortOrder() {
        // 필터·정렬로 목록이 다시 세워져도 항목의 변동 표시(급상승순 전체 순위 기준)는 그대로다.
        val up = item(rank = 3, previousRank = 6, rankDelta = 3).copy(
            videoId = "AAAAAAAAAAA", category = "게임", viewsPerHour = 100.0,
        )
        val down = item(rank = 5, previousRank = 3, rankDelta = -2).copy(
            videoId = "BBBBBBBBBBB", category = "게임", viewsPerHour = 50.0,
        )
        val other = item(rank = 1, previousRank = 1, rankDelta = 0).copy(
            videoId = "CCCCCCCCCCC", category = "음악", viewsPerHour = 500.0,
        )
        val doc = RankingsDocument(
            updatedAt = "2026-12-20T10:00:00Z",
            regions = mapOf(
                "domestic" to RegionData(
                    label = "국내",
                    periods = mapOf(
                        "daily" to PeriodData(
                            label = "일간",
                            windowHours = 48,
                            items = listOf(other, up, down),
                        ),
                    ),
                ),
            ),
        )
        val filtered = selectRankings(doc, Region.DOMESTIC, Period.DAILY, VideoType.ALL, category = "게임")
        assertEquals(listOf("AAAAAAAAAAA", "BBBBBBBBBBB"), filtered.map { it.videoId })
        assertEquals(listOf("▲3", "▼2"), filtered.map { rankChangeLabel(it) })
        // 조회수순으로 바꿔도 변동 표시는 그대로
        val byViews = selectRankings(
            doc, Region.DOMESTIC, Period.DAILY, VideoType.ALL, category = "게임", sortOrder = SortOrder.VIEWS,
        )
        assertEquals(listOf("▲3", "▼2"), byViews.map { rankChangeLabel(it) })
    }
}
