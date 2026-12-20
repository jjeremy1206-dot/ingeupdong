package com.ingeupdong.android.util

import com.ingeupdong.android.data.RankingItem
import java.net.URLEncoder

/** 유튜브 영상 주소: 일반 영상은 watch, 쇼츠는 shorts 경로. */
fun youtubeUrl(videoId: String, isShort: Boolean): String =
    if (isShort) "https://www.youtube.com/shorts/$videoId"
    else "https://www.youtube.com/watch?v=$videoId"

/** 카드 탭 시 여는 주소. 데이터에 url 이 있으면 그대로, 없으면 규칙으로 만든다. */
fun youtubeUrlFor(item: RankingItem): String =
    item.url.takeIf { it.isNotBlank() } ?: youtubeUrl(item.videoId, item.isShort)

/**
 * 앱 내 검색 결과가 없을 때 외부 유튜브(앱/브라우저)로 넘길 검색 주소.
 * 검색어는 앞뒤 공백을 제거하고 UTF-8 로 URL 인코딩한다(공백은 %20).
 * 예: youtubeSearchUrl("원이 잘부탁") -> https://www.youtube.com/results?search_query=%EC%9B%90%EC%9D%B4%20%EC%9E%98%EB%B6%80%ED%83%81
 */
fun youtubeSearchUrl(query: String): String =
    "https://www.youtube.com/results?search_query=" + encodeYoutubeQuery(query)

/** 검색어를 쿼리 파라미터용으로 URL 인코딩한다(공백은 +가 아닌 %20). */
fun encodeYoutubeQuery(query: String): String =
    URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
