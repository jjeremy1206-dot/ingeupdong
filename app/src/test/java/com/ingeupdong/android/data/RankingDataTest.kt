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
    fun bundledAsset_sortedByViewsAndUrlsMatchType() {
        val doc = parseRankings(bundledJson)!!
        for (region in Region.entries) {
            for (period in Period.entries) {
                val items = selectRankings(doc, region, period, VideoType.ALL)
                val sorted = items.sortedByDescending { it.views }
                assertEquals(sorted.map { it.videoId }, items.map { it.videoId })
                for (item in items) {
                    assertTrue(item.views > 0)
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
    }
}
