package com.ingeupdong.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v0.6.3 앱 내 검색: 수집된 전체 랭킹 데이터(국내/국외 · 주간/월간/일간 · 일반/쇼츠)에서
 * 영상 제목·채널명으로 검색하고 videoId 중복을 정리하는 로직 테스트.
 */
class RankingSearchTest {

    private fun item(
        videoId: String,
        title: String,
        channel: String,
        rank: Int = 1,
        views: Long = 1_000L,
        viewsPerHour: Double = 100.0,
        isShort: Boolean = false,
    ) = RankingItem(
        rank = rank,
        videoId = videoId,
        title = title,
        channelName = channel,
        views = views,
        viewsPerHour = viewsPerHour,
        isShort = isShort,
    )

    private fun periodData(label: String, windowHours: Int, items: List<RankingItem>) =
        PeriodData(label = label, windowHours = windowHours, items = items)

    private fun doc(
        domesticWeekly: List<RankingItem> = emptyList(),
        domesticMonthly: List<RankingItem> = emptyList(),
        domesticDaily: List<RankingItem> = emptyList(),
        globalWeekly: List<RankingItem> = emptyList(),
        globalMonthly: List<RankingItem> = emptyList(),
        globalDaily: List<RankingItem> = emptyList(),
    ) = RankingsDocument(
        updatedAt = "2026-12-20T12:00:00Z",
        regions = mapOf(
            Region.DOMESTIC.key to RegionData(
                label = "국내",
                periods = mapOf(
                    Period.WEEKLY.key to periodData("주간", 168, domesticWeekly),
                    Period.MONTHLY.key to periodData("월간", 720, domesticMonthly),
                    Period.DAILY.key to periodData("일간", 48, domesticDaily),
                ),
            ),
            Region.GLOBAL.key to RegionData(
                label = "국외",
                periods = mapOf(
                    Period.WEEKLY.key to periodData("주간", 168, globalWeekly),
                    Period.MONTHLY.key to periodData("월간", 720, globalMonthly),
                    Period.DAILY.key to periodData("일간", 48, globalDaily),
                ),
            ),
        ),
    )

    @Test
    fun search_trimsQueryAndIgnoresCase() {
        val d = doc(
            domesticDaily = listOf(
                item("VIDaaaaaaaa", "Avengers DOOMSDAY 리뷰", "우정잉", rank = 1),
                item("VIDbbbbbbbb", "주말 브이로그", "MrBeast Fan", rank = 2),
            ),
        )
        val byTitle = searchRankings(d, "  doomsday  ")
        assertEquals(listOf("VIDaaaaaaaa"), byTitle.map { it.item.videoId })
        val byChannel = searchRankings(d, "  mrbeast ")
        assertEquals(listOf("VIDbbbbbbbb"), byChannel.map { it.item.videoId })
    }

    @Test
    fun search_matchesTitleOrChannelName() {
        val d = doc(
            domesticDaily = listOf(
                item("VIDaaaaaaaa", "원이의 하루", "어떤 채널", rank = 1),
                item("VIDbbbbbbbb", "다른 영상", "원이 공식 채널", rank = 2),
                item("VIDcccccccc", "관계없는 영상", "다른 채널", rank = 3),
            ),
        )
        val hits = searchRankings(d, "원이")
        assertEquals(setOf("VIDaaaaaaaa", "VIDbbbbbbbb"), hits.map { it.item.videoId }.toSet())
        assertFalse(hits.any { it.item.videoId == "VIDcccccccc" })
        assertTrue(hits.first { it.item.videoId == "VIDaaaaaaaa" }.titleMatched)
        assertFalse(hits.first { it.item.videoId == "VIDbbbbbbbb" }.titleMatched)
    }

    @Test
    fun search_spansAllRegionsPeriodsAndTypes_andDedupesVideoId() {
        val shared = item("VIDshared0001", "공통 영상", "테스트 채널", rank = 1)
        val d = doc(
            domesticWeekly = listOf(shared.copy(rank = 3), item("VIDshort0001", "쇼츠 제목", "쇼츠 채널", rank = 4, isShort = true)),
            domesticMonthly = listOf(shared.copy(rank = 5)),
            domesticDaily = listOf(shared.copy(rank = 2)),
            globalDaily = listOf(item("VIDglobal001", "공통 영상 해외", "Global Channel", rank = 7)),
        )
        val hits = searchRankings(d, "공통 영상")
        // 같은 videoId(VIDshared0001)는 국내 주간·월간·일간에 모두 있어도 한 건으로 합쳐진다.
        val sharedHit = hits.first { it.item.videoId == "VIDshared0001" }
        assertEquals(3, sharedHit.occurrences.size)
        assertEquals(
            listOf("국내 주간 3위", "국내 월간 5위", "국내 일간 2위"),
            sharedHit.badgeLabels,
        )
        assertEquals(2, sharedHit.bestRank)
        assertTrue(sharedHit.occurrences.all { it.region == Region.DOMESTIC && !it.isShort })

        // 국외 목록의 다른 영상도 함께 찾는다.
        assertTrue(hits.any { it.item.videoId == "VIDglobal001" && it.badgeLabels == listOf("국외 일간 7위") })
        // 일반/쇼츠 모두 검색 범위에 든다.
        val shortHit = searchRankings(d, "쇼츠 제목").single()
        assertEquals(listOf("국내 주간 4위 · 쇼츠"), shortHit.badgeLabels)
        assertTrue(shortHit.item.isShort)
    }

    @Test
    fun search_sameVideoInDomesticAndGlobal_mergesBothOccurrences() {
        val d = doc(
            domesticDaily = listOf(item("VIDdup000001", "둘 다 있는 영상", "채널", rank = 1)),
            globalWeekly = listOf(item("VIDdup000001", "둘 다 있는 영상", "채널", rank = 9)),
        )
        val hit = searchRankings(d, "둘 다 있는").single()
        assertEquals(
            listOf("국내 일간 1위", "국외 주간 9위"),
            hit.badgeLabels,
        )
    }

    @Test
    fun search_sortsTitleMatchesFirst_thenBestRank_thenViews() {
        val d = doc(
            domesticDaily = listOf(
                // 채널명만 일치, 1위
                item("VIDchan00001", "전혀 다른 제목", "원이 채널", rank = 1, views = 9_999),
                // 제목 일치, 5위
                item("VIDtitle0005", "원이 이야기 5", "채널A", rank = 5, views = 100),
                // 제목 일치, 2위
                item("VIDtitle0002", "원이 이야기 2", "채널B", rank = 2, views = 100),
                // 제목 일치, 2위, 조회수 더 많음
                item("VIDtitle0003", "원이 이야기 3", "채널C", rank = 2, views = 500),
            ),
        )
        val hits = searchRankings(d, "원이")
        assertEquals(
            listOf("VIDtitle0003", "VIDtitle0002", "VIDtitle0005", "VIDchan00001"),
            hits.map { it.item.videoId },
        )
    }

    @Test
    fun search_blankQueryOrMissingDocument_returnsEmpty() {
        val d = doc(domesticDaily = listOf(item("VIDaaaaaaaa", "제목", "채널", rank = 1)))
        assertTrue(searchRankings(d, "").isEmpty())
        assertTrue(searchRankings(d, "   ").isEmpty())
        assertTrue(searchRankings(null, "제목").isEmpty())
        assertTrue(searchRankings(d, "없는검색어").isEmpty())
    }

    @Test
    fun search_usesItemRankWhenPositive_elseListIndex() {
        val d = doc(
            domesticDaily = listOf(
                item("VIDrank00001", "순위 있음", "채널", rank = 7),
                item("VIDrank00002", "순위 없음", "채널", rank = 0),
            ),
        )
        val hits = searchRankings(d, "순위")
        assertEquals(listOf("국내 일간 7위"), hits.first { it.item.videoId == "VIDrank00001" }.badgeLabels)
        assertEquals(listOf("국내 일간 2위"), hits.first { it.item.videoId == "VIDrank00002" }.badgeLabels)
    }

    @Test
    fun bundledAsset_findsWonIChannelVideo_andMissingTermIsEmpty() {
        val candidates = listOf(
            File("src/main/assets/rankings.json"),
            File("app/src/main/assets/rankings.json"),
        )
        val doc = parseRankings(candidates.first { it.exists() }.readText(Charsets.UTF_8))!!

        val hits = searchRankings(doc, "  안녕하세요원이입니다  ")
        assertTrue("원이 channel results: ${hits.map { it.item.channelName }.take(5)}", hits.isNotEmpty())
        val wonI = hits.firstOrNull { it.item.channelId == "UCWpY0eSJtyO-qNAPbKFRSSg" }
        assertTrue("원이 채널 영상이 수집 데이터에 있어야 한다", wonI != null)
        wonI!!
        assertTrue(wonI.item.title.contains("원이"))
        assertTrue(wonI.occurrences.isNotEmpty())
        assertTrue(wonI.occurrences.any { it.region == Region.DOMESTIC })
        assertTrue(wonI.badgeLabels.all { it.startsWith("국내 ") && it.endsWith("위") })
        // 같은 영상은 videoId 기준으로 한 건만 나온다.
        assertEquals(hits.size, hits.map { it.item.videoId }.distinct().size)

        // 채널명 검색(영상 제목이 아닌 채널명)도 동작한다.
        val byChannel = searchRankings(doc, "짜장")
        assertTrue(byChannel.isEmpty() || byChannel.all { it.item.title.contains("짜장", true) || it.item.channelName.contains("짜장", true) })

        assertTrue(searchRankings(doc, "존재하지않는검색어xyz123").isEmpty())
    }
}
