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

    @Test
    fun youtubeSearchUrl_trimsAndUrlEncodesKorean() {
        assertEquals(
            "https://www.youtube.com/results?search_query=%EC%9B%90%EC%9D%B4%20%EC%9E%98%EB%B6%80%ED%83%81",
            youtubeSearchUrl("  원이 잘부탁  "),
        )
    }

    @Test
    fun youtubeSearchUrl_encodesSpecialCharactersAndSpacesAsPercent20() {
        assertEquals(
            "https://www.youtube.com/results?search_query=BTS%20%26%20IU",
            youtubeSearchUrl("BTS & IU"),
        )
        assertEquals("a%2Bb%20c", encodeYoutubeQuery(" a+b c "))
        assertEquals("", encodeYoutubeQuery("   "))
    }

    @Test
    fun youtubeSearchUrl_emptyQueryHasEmptyParameter() {
        assertEquals("https://www.youtube.com/results?search_query=", youtubeSearchUrl("   "))
    }
}
