package com.ingeupdong.android.ui

import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.PeriodData
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region
import com.ingeupdong.android.data.RegionData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.6.3 검색 상태 전이(AppViewModel.kt 의 순수 상태 함수)와
 * 화면 상태에서 전체 랭킹 데이터 검색 결과를 만드는 로직 테스트.
 */
class AppViewModelSearchTest {

    private fun item(rank: Int, videoId: String, title: String, channel: String, views: Long = 1_000L) =
        RankingItem(rank = rank, videoId = videoId, title = title, channelName = channel, views = views, viewsPerHour = 10.0)

    private val doc = RankingsDocument(
        updatedAt = "2026-12-20T12:00:00Z",
        regions = mapOf(
            Region.DOMESTIC.key to RegionData(
                label = "국내",
                periods = mapOf(
                    Period.DAILY.key to PeriodData(
                        label = "일간",
                        windowHours = 48,
                        items = listOf(
                            item(1, "VIDdaily0001", "원이 새 영상", "안녕하세요원이입니다잘부탁드립니다"),
                            item(2, "VIDdaily0002", "다른 영상", "다른 채널"),
                        ),
                    ),
                    Period.WEEKLY.key to PeriodData(
                        label = "주간",
                        windowHours = 168,
                        items = listOf(
                            item(3, "VIDdaily0001", "원이 새 영상", "안녕하세요원이입니다잘부탁드립니다"),
                            item(4, "VIDweekly002", "주간 영상", "주간 채널"),
                        ),
                    ),
                ),
            ),
            Region.GLOBAL.key to RegionData(
                label = "국외",
                periods = mapOf(
                    Period.DAILY.key to PeriodData(
                        label = "일간",
                        windowHours = 48,
                        items = listOf(item(1, "VIDglobal001", "Won-i clip", "Won-i Global")),
                    ),
                ),
            ),
        ),
    )

    @Test
    fun openedSearch_setsVisibleAndKeepsExistingQuery() {
        val state = RankingUiState(searchVisible = false, searchQuery = "원이")
        val opened = state.openedSearch()
        assertTrue(opened.searchVisible)
        assertEquals("원이", opened.searchQuery)
        // 다른 상태(지역·기간·문서 등)는 그대로 둔다.
        assertEquals(state.region, opened.region)
        assertEquals(state.period, opened.period)
    }

    @Test
    fun withSearchQuery_updatesQueryOnly() {
        val state = RankingUiState(searchVisible = true)
        val updated = state.withSearchQuery("둠스데이")
        assertEquals("둠스데이", updated.searchQuery)
        assertTrue(updated.searchVisible)
    }

    @Test
    fun closedSearch_hidesAndClearsQuery() {
        val state = RankingUiState(searchVisible = true, searchQuery = "원이")
        val closed = state.closedSearch()
        assertFalse(closed.searchVisible)
        assertEquals("", closed.searchQuery)
    }

    @Test
    fun isSearching_requiresVisibleAndNonBlankQuery() {
        assertFalse(RankingUiState(searchVisible = true, searchQuery = "").isSearching())
        assertFalse(RankingUiState(searchVisible = true, searchQuery = "   ").isSearching())
        assertFalse(RankingUiState(searchVisible = false, searchQuery = "원이").isSearching())
        assertTrue(RankingUiState(searchVisible = true, searchQuery = "원이").isSearching())
    }

    @Test
    fun searchResults_searchesWholeDocumentAndDedupesVideoId() {
        val state = RankingUiState(document = doc, searchVisible = true, searchQuery = "  원이 ")
        val hits = state.searchResults()
        // 같은 영상(VIDdaily0001)이 일간·주간에 있어도 한 건으로 합쳐진다.
        assertEquals(1, hits.size)
        val hit = hits.single()
        assertEquals("VIDdaily0001", hit.item.videoId)
        assertEquals(listOf("국내 주간 3위", "국내 일간 1위"), hit.badgeLabels)
    }

    @Test
    fun searchResults_looksBeyondCurrentTabRegionAndPeriod() {
        // 화면 상태가 국내·주간을 보고 있어도 국외·일간 데이터까지 검색한다.
        val state = RankingUiState(
            document = doc,
            region = Region.DOMESTIC,
            period = Period.WEEKLY,
            searchVisible = true,
            searchQuery = "won-i",
        )
        val hits = state.searchResults()
        assertEquals(listOf("VIDglobal001"), hits.map { it.item.videoId })
        assertEquals(listOf("국외 일간 1위"), hits.single().badgeLabels)
    }

    @Test
    fun searchResults_blankQueryOrNoDocument_returnsEmpty() {
        assertTrue(RankingUiState(document = doc, searchVisible = true, searchQuery = "   ").searchResults().isEmpty())
        assertTrue(RankingUiState(document = null, searchVisible = true, searchQuery = "원이").searchResults().isEmpty())
        assertTrue(RankingUiState(document = doc, searchVisible = true, searchQuery = "없는검색어").searchResults().isEmpty())
    }
}
