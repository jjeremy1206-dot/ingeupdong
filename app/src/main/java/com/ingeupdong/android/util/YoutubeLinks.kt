package com.ingeupdong.android.util

import com.ingeupdong.android.data.RankingItem

/** 유튜브 영상 주소: 일반 영상은 watch, 쇼츠는 shorts 경로. */
fun youtubeUrl(videoId: String, isShort: Boolean): String =
    if (isShort) "https://www.youtube.com/shorts/$videoId"
    else "https://www.youtube.com/watch?v=$videoId"

/** 카드 탭 시 여는 주소. 데이터에 url 이 있으면 그대로, 없으면 규칙으로 만든다. */
fun youtubeUrlFor(item: RankingItem): String =
    item.url.takeIf { it.isNotBlank() } ?: youtubeUrl(item.videoId, item.isShort)
