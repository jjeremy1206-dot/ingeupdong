package com.ingeupdong.android.util

import com.ingeupdong.android.data.RankingItem
import org.junit.Assert.assertEquals
import org.junit.Test

class YoutubeLinksTest {

    private fun item(videoId: String, isShort: Boolean, url: String = "") = RankingItem(
        videoId = videoId,
        title = "t",
        channelName = "c",
        views = 100,
        isShort = isShort,
        url = url,
    )

    @Test
    fun youtubeUrl_watchAndShorts() {
        assertEquals("https://www.youtube.com/watch?v=abc12345678", youtubeUrl("abc12345678", false))
        assertEquals("https://www.youtube.com/shorts/abc12345678", youtubeUrl("abc12345678", true))
    }

    @Test
    fun youtubeUrlFor_prefersStoredUrlAndFallsBackToRule() {
        assertEquals(
            "https://www.youtube.com/shorts/abcdefghijk",
            youtubeUrlFor(item("abcdefghijk", true, "https://www.youtube.com/shorts/abcdefghijk")),
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abcdefghijk",
            youtubeUrlFor(item("abcdefghijk", false, "")),
        )
        assertEquals(
            "https://www.youtube.com/shorts/abcdefghijk",
            youtubeUrlFor(item("abcdefghijk", true, "")),
        )
    }
}
