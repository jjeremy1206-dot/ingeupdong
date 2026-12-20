package com.ingeupdong.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RankingDataTest {

    private val bundledJson: String by lazy {
        val candidates = listOf(File("src/main/assets/rankings.json"), File("app/src/main/assets/rankings.json"))
        candidates.first { it.exists() }.readText(Charsets.UTF_8)
    }

    @Test
    fun bundledAsset_parsesAndIsUsable() {
        val doc = parseRankings(bundledJson)
        assertNotNull(doc)
        doc!!
        assertEquals(1, doc.schemaVersion)
        assertEquals("인급동", doc.app)
        assertTrue(doc.updatedAt.isNotBlank())
        assertTrue(isUsableRankings(doc))
        assertTrue(channelCount(doc, Region.DOMESTIC) >= 50)
        assertTrue(channelCount(doc, Region.GLOBAL) >= 50)
    }

    @Test
    fun bundledAsset_hasEnoughItemsForEveryFilter() {
        val doc = parseRankings(bundledJson)!!
        for (region in Region.entries) {
            for (period in Period.entries) {
                val all = selectRankings(doc, region, period, VideoType.ALL)
                val regular = selectRankings(doc, region, period, VideoType.REGULAR)
                val shorts = selectRankings(doc, region, period, VideoType.SHORTS)
                assertTrue("$region/$period all", all.size >= 50)
                assertTrue("$region/$period regular", regular.size >= 30)
                assertTrue("$region/$period shorts", shorts.size >= 30)
                assertEquals(all.size, regular.size + shorts.size)
                assertTrue(regular.all { !it.isShort })
                assertTrue(shorts.all { it.isShort })
                val counts = countByType(doc, region, period)
                assertEquals(all.size, counts.first)
                assertEquals(regular.size, counts.second)
                assertEquals(shorts.size, counts.third)
            }
        }
    }

    @Test
    fun bundledAsset_sortedByRisingAndUrlsMatchType() {
        val doc = parseRankings(bundledJson)!!
        for (region in Region.entries) {
            for (period in Period.entries) {
                val items = selectRankings(doc, region, period, VideoType.ALL)
                // 기본 정렬: 급상승순(시간당 조회수 내림차순)
                val sortedByRising = items.sortedWith(
                    compareByDescending<RankingItem> { it.viewsPerHour }
                        .thenByDescending { it.views }
                        .thenBy { it.videoId },
                )
                assertEquals("$region/$period rising order", sortedByRising.map { it.videoId }, items.map { it.videoId })

                // 조회수순 전환: 누적 조회수 내림차순
                val byViews = selectRankings(doc, region, period, VideoType.ALL, sortOrder = SortOrder.VIEWS)
                val sortedByViews = items.sortedWith(
                    compareByDescending<RankingItem> { it.views }
                        .thenByDescending { it.viewsPerHour }
                        .thenBy { it.videoId },
                )
                assertEquals("$region/$period views order", sortedByViews.map { it.videoId }, byViews.map { it.videoId })

                // 정렬 기준이 다르면 순서도 실제로 달라야 한다(같은 데이터를 단순 재정렬한 것이 아님)
                assertTrue(items.map { it.views } != items.map { it.views }.sortedDescending() || items.size < 3)

                for (item in items) {
                    assertTrue(item.views > 0)
                    // delta 기반 항목은 증가량이 0이면 viewsPerHour == 0.0 이 될 수 있다.
                    assertTrue("$region/$period viewsPerHour", item.viewsPerHour >= 0.0)
                    assertTrue(
                        "$region/$period viewsPerHourSource=${item.viewsPerHourSource}",
                        item.viewsPerHourSource == "delta" || item.viewsPerHourSource == "avg",
                    )
                    if (item.viewsPerHourSource == "delta") {
                        // v0.4.0: 근사 조회수(viewsApprox=true)는 절대 delta 가 될 수 없고, deltaHours >= 1시간이어야 한다.
                        assertFalse("$region/$period viewsApprox item must not be delta", item.viewsApprox)
                        val dv = item.deltaViews
                        val dh = item.deltaHours
                        val dvph = item.deltaViewsPerHour
                        assertNotNull("deltaViews", dv)
                        assertNotNull("deltaHours", dh)
                        assertNotNull("deltaViewsPerHour", dvph)
                        assertTrue("deltaViews >= 0", dv!! >= 0L)
                        assertTrue("deltaHours >= 1.0", dh!! >= 1.0)
                        // deltaViewsPerHour = round(deltaViews / deltaHours, 1) — 소수 첫째 자리 반올림 오차(<= 0.05)만 허용
                        assertEquals("deltaViewsPerHour", dv / dh, dvph!!, 0.051)
                        assertEquals("viewsPerHour == deltaViewsPerHour", dvph, item.viewsPerHour, 1e-9)
                    } else {
                        assertTrue("avg viewsPerHour > 0", item.viewsPerHour > 0.0)
                        assertNull("avg deltaViews", item.deltaViews)
                        assertNull("avg deltaHours", item.deltaHours)
                        assertNull("avg deltaViewsPerHour", item.deltaViewsPerHour)
                    }
                    assertTrue(item.title.isNotBlank())
                    assertTrue(item.channelName.isNotBlank())
                    if (item.isShort) {
                        assertEquals("https://www.youtube.com/shorts/${item.videoId}", item.url)
                    } else {
                        assertEquals("https://www.youtube.com/watch?v=${item.videoId}", item.url)
                    }
                }
            }
        }
    }

    @Test
    fun bundledAsset_categoryFilterCoversEveryCategory() {
        val doc = parseRankings(bundledJson)!!
        for (region in Region.entries) {
            for (period in Period.entries) {
                val categories = availableCategories(doc, region, period, VideoType.ALL)
                assertTrue("$region/$period categories: $categories", categories.size >= 4)
                assertEquals(categories.size, categories.distinct().size)
                val all = selectRankings(doc, region, period, VideoType.ALL)
                // 카테고리별 항목 수 합이 전체와 같고, 많은 순서로 정렬된다
                val counts = categories.map { c -> all.count { it.category == c } }
                assertEquals(counts, counts.sortedDescending())
                assertEquals(all.size, counts.sum())

                for (category in categories) {
                    val filtered = selectRankings(doc, region, period, VideoType.ALL, category = category)
                    assertTrue(filtered.isNotEmpty())
                    assertTrue(filtered.all { it.category == category })
                    val vphs = filtered.map { it.viewsPerHour }
                    assertEquals(vphs, vphs.sortedDescending())
                    // 카테고리 + 조회수순 조합
                    val byViews = selectRankings(
                        doc, region, period, VideoType.ALL, category = category, sortOrder = SortOrder.VIEWS,
                    )
                    assertEquals(filtered.size, byViews.size)
                    assertTrue(byViews.all { it.category == category })
                    val views = byViews.map { it.views }
                    assertEquals(views, views.sortedDescending())
                }
                // 영상 구분 + 카테고리 조합
                val first = categories.first()
                val regular = selectRankings(doc, region, period, VideoType.REGULAR, category = first)
                assertTrue(regular.all { !it.isShort && it.category == first })
                val shorts = selectRankings(doc, region, period, VideoType.SHORTS, category = first)
                assertTrue(shorts.all { it.isShort && it.category == first })
                // 없는 카테고리는 빈 목록
                assertTrue(selectRankings(doc, region, period, VideoType.ALL, category = "없는 카테고리").isEmpty())
            }
        }
    }

    @Test
    fun bundledAsset_hasRankChangeAndCategorySourceFields() {
        val doc = parseRankings(bundledJson)!!
        var ruleItems = 0
        for (region in Region.entries) {
            for (period in Period.entries) {
                for (item in selectRankings(doc, region, period, VideoType.ALL)) {
                    assertTrue(
                        "$region/$period categorySource=${item.categorySource}",
                        item.categorySource == "rule" || item.categorySource == "channel",
                    )
                    if (item.categorySource == "rule") ruleItems++
                    if (item.isNewEntry) {
                        assertNull("$region/$period ${item.videoId} previousRank", item.previousRank)
                        assertNull("$region/$period ${item.videoId} rankDelta", item.rankDelta)
                    } else {
                        assertNotNull("$region/$period ${item.videoId} previousRank", item.previousRank)
                        assertNotNull("$region/$period ${item.videoId} rankDelta", item.rankDelta)
                        assertEquals(
                            "$region/$period ${item.videoId} rankDelta == previousRank - rank",
                            item.previousRank!! - item.rank,
                            item.rankDelta,
                        )
                    }
                    assertTrue("rank 1..", item.rank >= 1)
                    if (item.previousRank != null) assertTrue(item.previousRank!! >= 1)
                }
            }
        }
        // 보정 규칙이 실제 수집 데이터에 적용된 항목이 있다 (예: 우정잉 영화 리뷰, KBS Drama 선공개 → 영화/드라마)
        assertTrue("rule-corrected items", ruleItems > 0)
        val domesticCats = domesticCategories(doc)
        assertTrue("영화 category: $domesticCats", domesticCats.contains("영화"))
        assertTrue("드라마 category: $domesticCats", domesticCats.contains("드라마"))
        // 국내 목록에 실제 항목이 있는 카테고리만 들어간다
        val domesticAll = Period.entries.flatMap { selectRankings(doc, Region.DOMESTIC, it, VideoType.ALL) }
        assertEquals(domesticAll.map { it.category }.toSet(), domesticCats.toSet())
    }

    @Test
    fun parseRankings_rejectsBrokenInput() {
        assertNull(parseRankings(""))
        assertNull(parseRankings("not json"))
        assertNull(parseRankings("{\"schemaVersion\":2,\"regions\":{}}"))
        assertNull(parseRankings("{\"schemaVersion\":1,\"regions\":{}}"))
    }

    @Test
    fun pickNewerDocument_prefersNewerUpdatedAt() {
        val bundled = parseRankings(bundledJson)!!
        val older = bundled.copy(updatedAt = "2020-01-01T00:00:00Z")
        val newer = bundled.copy(updatedAt = "2030-01-01T00:00:00Z")
        assertEquals(bundled, pickNewerDocument(bundled, older))
        assertEquals(newer, pickNewerDocument(bundled, newer))
        assertEquals(bundled, pickNewerDocument(bundled, null))
        assertEquals(newer, pickNewerDocument(null, newer))
        assertFalse(isUsableRankings(null))
    }

    @Test
    fun filterEnums_matchJsonKeysAndLabels() {
        assertEquals(listOf("domestic", "global"), Region.entries.map { it.key })
        assertEquals(listOf("주간", "월간", "일간"), Period.entries.map { it.label })
        assertEquals(listOf("weekly", "monthly", "daily"), Period.entries.map { it.key })
        assertEquals(listOf("전체", "일반 영상", "쇼츠"), VideoType.entries.map { it.label })
        assertEquals(Period.WEEKLY, Period.entries.first())
        assertEquals(listOf("급상승순", "조회수순"), SortOrder.entries.map { it.label })
        assertEquals(SortOrder.RISING, SortOrder.entries.first())
    }
}
