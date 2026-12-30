package com.ingeupdong.android.favorites

import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.PeriodData
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region
import com.ingeupdong.android.data.RegionData
import com.ingeupdong.android.util.formatSavedAtKr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 즐겨찾기 저장 로직(FavoritesStore 가 쓰는 순수 토글·코덱·채널 급상승 모으기) 단위 테스트.
 * 회원가입 없이 기기(SharedPreferences JSON)에 영상 스냅샷과 채널을 저장하는 규칙을 검증한다.
 */
class FavoritesStoreTest {

    private fun item(
        videoId: String,
        title: String = "영상 $videoId",
        channelId: String = "UC_ch_1",
        channelName: String = "채널1",
        category: String = "예능·토크",
        views: Long = 10_000L,
        viewsPerHour: Double = 100.0,
        isShort: Boolean = false,
        rank: Int = 1,
        url: String = "",
    ) = RankingItem(
        rank = rank,
        videoId = videoId,
        title = title,
        channelId = channelId,
        channelName = channelName,
        category = category,
        views = views,
        viewsPerHour = viewsPerHour,
        viewsPerHourSource = "delta",
        publishedAt = "2026-12-29T03:00:00Z",
        durationSeconds = 185,
        durationText = "3:05",
        isShort = isShort,
        thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
        url = url,
    )

    // ── 영상 즐겨찾기 ──────────────────────────────────────────────────────

    @Test
    fun toggleVideoFavorite_addsSnapshot_thenRemovesOnSecondToggle() {
        val now = 1_767_000_000_000L
        val source = item("VID00000001", title = "인급동 테스트 영상", isShort = true)
        val added = toggleVideoFavorite(emptyList(), source, now)
        assertEquals(1, added.size)
        val fav = added.single()
        assertEquals("VID00000001", fav.videoId)
        assertEquals("인급동 테스트 영상", fav.title)
        assertEquals("UC_ch_1", fav.channelId)
        assertEquals("채널1", fav.channelName)
        assertEquals("https://i.ytimg.com/vi/VID00000001/hqdefault.jpg", fav.thumbnailUrl)
        assertEquals("https://www.youtube.com/shorts/VID00000001", fav.url)
        assertTrue(fav.isShort)
        assertEquals(185, fav.durationSeconds)
        assertEquals("3:05", fav.durationText)
        assertEquals(10_000L, fav.views)
        assertEquals(100.0, fav.viewsPerHour, 0.001)
        assertEquals("2026-12-29T03:00:00Z", fav.publishedAt)
        assertEquals("예능·토크", fav.category)
        assertEquals(now, fav.savedAtMillis)

        // 같은 영상을 다시 누르면 저장이 해제된다.
        val removed = toggleVideoFavorite(added, source, now + 1000)
        assertTrue(removed.isEmpty())
    }

    @Test
    fun toggleVideoFavorite_newestFirst_andKeepsOtherFavorites() {
        val a = item("VID_A")
        val b = item("VID_B")
        val list = toggleVideoFavorite(toggleVideoFavorite(emptyList(), a, 100L), b, 200L)
        assertEquals(listOf("VID_B", "VID_A"), list.map { it.videoId })

        // A 를 해제해도 B 는 남는다.
        val afterRemoveA = toggleVideoFavorite(list, a, 300L)
        assertEquals(listOf("VID_B"), afterRemoveA.map { it.videoId })
    }

    @Test
    fun toggleVideoFavorite_blankVideoIdIgnored() {
        val blank = item("")
        assertTrue(toggleVideoFavorite(emptyList(), blank, 100L).isEmpty())
    }

    @Test
    fun snapshot_keepsExplicitUrl_andRankingItemRoundTrips() {
        val source = item("VID_URL", url = "https://www.youtube.com/watch?v=VID_URL", isShort = false)
        val fav = FavoriteVideo.snapshotOf(source, 555L)
        assertEquals("https://www.youtube.com/watch?v=VID_URL", fav.url)
        assertEquals(555L, fav.savedAtMillis)

        val restored = fav.toRankingItem()
        assertEquals(source.videoId, restored.videoId)
        assertEquals(source.title, restored.title)
        assertEquals(source.channelId, restored.channelId)
        assertEquals(source.channelName, restored.channelName)
        assertEquals(source.thumbnailUrl, restored.thumbnailUrl)
        assertEquals(source.url, restored.url)
        assertEquals(source.isShort, restored.isShort)
        assertEquals(source.durationSeconds, restored.durationSeconds)
        assertEquals(source.durationText, restored.durationText)
        assertEquals(source.views, restored.views)
        assertEquals(source.viewsPerHour, restored.viewsPerHour, 0.001)
        assertEquals(source.publishedAt, restored.publishedAt)
        assertEquals(source.category, restored.category)
    }

    // ── 채널 즐겨찾기 ──────────────────────────────────────────────────────

    @Test
    fun toggleChannelFavorite_addsAndRemovesByChannelId() {
        val added = toggleChannelFavorite(emptyList(), "UC_ch_1", "채널1", "예능·토크", 100L)
        assertEquals(1, added.size)
        val fav = added.single()
        assertEquals("UC_ch_1", fav.channelId)
        assertEquals("채널1", fav.name)
        assertEquals("예능·토크", fav.category)
        assertEquals("UC_ch_1", fav.key)
        assertEquals(100L, fav.savedAtMillis)

        // 채널명이 바뀌어 들어와도 같은 channelId 면 해제된다.
        val removed = toggleChannelFavorite(added, "UC_ch_1", "채널1 새이름", "예능·토크", 200L)
        assertTrue(removed.isEmpty())
    }

    @Test
    fun toggleChannelFavorite_fallsBackToName_andIgnoresBlank() {
        val byName = toggleChannelFavorite(emptyList(), "", "이름만있는채널", "", 100L)
        assertEquals(1, byName.size)
        assertEquals("name:이름만있는채널", byName.single().key)
        // 같은 이름으로 다시 누르면 해제.
        assertTrue(toggleChannelFavorite(byName, "", " 이름만있는채널 ", "", 200L).isEmpty())
        // ID·이름 둘 다 없으면 저장하지 않는다.
        assertTrue(toggleChannelFavorite(emptyList(), " ", "  ", "", 100L).isEmpty())
    }

    @Test
    fun toggleChannelFavorite_newestFirst() {
        var list = toggleChannelFavorite(emptyList(), "UC_1", "하나", "게임", 100L)
        list = toggleChannelFavorite(list, "UC_2", "둘", "여행", 200L)
        assertEquals(listOf("UC_2", "UC_1"), list.map { it.key })
    }

    @Test
    fun favoriteIdAndKeySets() {
        val videos = listOf(FavoriteVideo(videoId = "V1"), FavoriteVideo(videoId = "V2"))
        assertEquals(setOf("V1", "V2"), favoriteVideoIds(videos))
        val channels = listOf(
            FavoriteChannel(channelId = "UC_1", name = "하나"),
            FavoriteChannel(channelId = "", name = "둘"),
        )
        assertEquals(setOf("UC_1", "name:둘"), favoriteChannelKeys(channels))
        assertEquals("", channelKey("", ""))
    }

    // ── JSON 저장/불러오기 ─────────────────────────────────────────────────

    @Test
    fun codec_roundTripsVideosAndChannels() {
        val videos = listOf(
            FavoriteVideo.snapshotOf(item("VID_B", isShort = true), 200L),
            FavoriteVideo.snapshotOf(item("VID_A"), 100L),
        )
        val rawVideos = FavoritesCodec.encodeVideos(videos)
        assertEquals(videos, FavoritesCodec.decodeVideos(rawVideos))

        val channels = listOf(
            FavoriteChannel("UC_2", "둘", "여행", 200L),
            FavoriteChannel("", "이름채널", "", 100L),
        )
        val rawChannels = FavoritesCodec.encodeChannels(channels)
        assertEquals(channels, FavoritesCodec.decodeChannels(rawChannels))
    }

    @Test
    fun codec_handlesBlankCorruptDuplicatesAndUnknownFields() {
        assertTrue(FavoritesCodec.decodeVideos(null).isEmpty())
        assertTrue(FavoritesCodec.decodeVideos("").isEmpty())
        assertTrue(FavoritesCodec.decodeVideos("{not json").isEmpty())
        assertTrue(FavoritesCodec.decodeChannels("not-json").isEmpty())

        val dup = """[{"videoId":"V1","title":"첫번째"},{"videoId":"V1","title":"두번째"},{"videoId":"","title":"빈ID"}]"""
        val decoded = FavoritesCodec.decodeVideos(dup)
        assertEquals(listOf("V1"), decoded.map { it.videoId })
        assertEquals("첫번째", decoded.single().title)

        val unknown = """[{"videoId":"V2","title":"새 필드 테스트","someFutureField":123}]"""
        assertEquals("새 필드 테스트", FavoritesCodec.decodeVideos(unknown).single().title)

        val blankChannel = """[{"channelId":"","name":""},{"channelId":"UC_OK","name":"괜찮음"},{"channelId":"UC_OK","name":"중복"}]"""
        val decodedChannels = FavoritesCodec.decodeChannels(blankChannel)
        assertEquals(listOf("UC_OK"), decodedChannels.map { it.key })
    }

    // ── 즐겨찾기 채널의 현재 랭킹 급상승 영상 모으기 ─────────────────────────

    private val doc = RankingsDocument(
        updatedAt = "2026-12-30T12:00:00Z",
        regions = mapOf(
            Region.DOMESTIC.key to RegionData(
                label = "국내",
                periods = mapOf(
                    Period.DAILY.key to PeriodData(
                        label = "일간",
                        windowHours = 48,
                        items = listOf(
                            item("VID_A", channelId = "UC_ch_1", channelName = "채널1", viewsPerHour = 100.0, rank = 1),
                            item("VID_B", channelId = "UC_ch_1", channelName = "채널1", viewsPerHour = 300.0, rank = 2),
                            item("VID_OTHER", channelId = "UC_ch_2", channelName = "다른채널", viewsPerHour = 999.0, rank = 3),
                        ),
                    ),
                    Period.WEEKLY.key to PeriodData(
                        label = "주간",
                        windowHours = 168,
                        items = listOf(
                            item("VID_A", channelId = "UC_ch_1", channelName = "채널1", viewsPerHour = 100.0, rank = 3),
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
                        items = listOf(
                            item("VID_A", channelId = "UC_ch_1", channelName = "채널1", viewsPerHour = 100.0, rank = 2),
                        ),
                    ),
                ),
            ),
        ),
    )

    @Test
    fun risingVideosForChannel_gathersAcrossRegionsPeriods_andSortsByRising() {
        val channel = FavoriteChannel(channelId = "UC_ch_1", name = "채널1")
        val hits = risingVideosForChannel(doc, channel)
        assertEquals(listOf("VID_B", "VID_A"), hits.map { it.item.videoId })
        assertEquals(300.0, hits.first().item.viewsPerHour, 0.001)
        // 같은 영상이 여러 목록에 있어도 한 건으로 합치고 뱃지에 목록·순위를 모은다.
        val a = hits.last()
        assertEquals(
            listOf("국내 주간 3위", "국내 일간 1위", "국외 일간 2위"),
            a.badgeLabels,
        )
    }

    @Test
    fun risingVideosForChannel_matchesByNameWhenNoId_andEmptyWhenAbsent() {
        val byName = FavoriteChannel(channelId = "", name = "다른채널")
        assertEquals(listOf("VID_OTHER"), risingVideosForChannel(doc, byName).map { it.item.videoId })

        val absent = FavoriteChannel(channelId = "UC_not_in_rankings", name = "어디에도 없음")
        assertTrue(risingVideosForChannel(doc, absent).isEmpty())
        assertTrue(risingVideosForChannel(null, byName).isEmpty())
    }

    @Test
    fun risingVideosForChannel_tieBreaksByViewsThenVideoId() {
        val d = RankingsDocument(
            regions = mapOf(
                "domestic" to RegionData(
                    periods = mapOf(
                        "daily" to PeriodData(
                            items = listOf(
                                item("VID_C", channelId = "UC_x", views = 500, viewsPerHour = 50.0, rank = 1),
                                item("VID_B", channelId = "UC_x", views = 900, viewsPerHour = 50.0, rank = 2),
                                item("VID_A", channelId = "UC_x", views = 900, viewsPerHour = 50.0, rank = 3),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val hits = risingVideosForChannel(d, FavoriteChannel(channelId = "UC_x"))
        assertEquals(listOf("VID_A", "VID_B", "VID_C"), hits.map { it.item.videoId })
        assertFalse(hits.isEmpty())
    }

    // ── 저장 시각 표시 ─────────────────────────────────────────────────────

    @Test
    fun formatSavedAtKr_showsKstMonthDay() {
        // 2026-12-30T01:00:00Z = 2026-12-30 10:00 KST
        val millis = Instant.parse("2026-12-30T01:00:00Z").toEpochMilli()
        assertEquals("12월 30일 저장", formatSavedAtKr(millis))
        assertEquals("저장됨", formatSavedAtKr(0L))
    }
}
