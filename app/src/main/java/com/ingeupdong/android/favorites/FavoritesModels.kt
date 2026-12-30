package com.ingeupdong.android.favorites

import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.util.youtubeUrl
import kotlinx.serialization.Serializable

/**
 * 영상 즐겨찾기 한 건 — 저장 시점의 스냅샷.
 * 랭킹이 갱신되어 영상이 목록에서 사라져도 이 스냅샷만으로 카드를 다시 그리고 유튜브를 열 수 있다.
 */
@Serializable
data class FavoriteVideo(
    val videoId: String,
    val title: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val thumbnailUrl: String = "",
    /** 유튜브 영상 주소(비어 있으면 videoId·isShort 로 만든다). */
    val url: String = "",
    val isShort: Boolean = false,
    val durationSeconds: Int? = null,
    val durationText: String? = null,
    val views: Long = 0L,
    val viewsPerHour: Double = 0.0,
    val publishedAt: String = "",
    val category: String = "",
    /** 저장한 시각(에포크 밀리초). */
    val savedAtMillis: Long = 0L,
) {
    /** 저장해 둔 스냅샷을 카드 표시·유튜브 열기용 [RankingItem] 으로 되살린다. */
    fun toRankingItem(): RankingItem = RankingItem(
        videoId = videoId,
        title = title,
        channelId = channelId,
        channelName = channelName,
        category = category,
        views = views,
        viewsPerHour = viewsPerHour,
        publishedAt = publishedAt,
        durationSeconds = durationSeconds,
        durationText = durationText,
        isShort = isShort,
        thumbnailUrl = thumbnailUrl,
        url = url.ifBlank { youtubeUrl(videoId, isShort) },
    )

    companion object {
        /** 랭킹 카드의 [RankingItem] 을 저장용 스냅샷으로 복사한다. */
        fun snapshotOf(item: RankingItem, savedAtMillis: Long): FavoriteVideo = FavoriteVideo(
            videoId = item.videoId,
            title = item.title,
            channelId = item.channelId,
            channelName = item.channelName,
            thumbnailUrl = item.thumbnailUrl,
            url = item.url.ifBlank { youtubeUrl(item.videoId, item.isShort) },
            isShort = item.isShort,
            durationSeconds = item.durationSeconds,
            durationText = item.durationText,
            views = item.views,
            viewsPerHour = item.viewsPerHour,
            publishedAt = item.publishedAt,
            category = item.category,
            savedAtMillis = savedAtMillis,
        )
    }
}

/**
 * 채널 즐겨찾기 한 건. 채널 ID 가 없는 예전 데이터는 채널명으로 대신 찾는다.
 */
@Serializable
data class FavoriteChannel(
    val channelId: String = "",
    val name: String = "",
    val category: String = "",
    val savedAtMillis: Long = 0L,
) {
    /** 저장·조회용 키: 채널 ID 가 있으면 채널 ID, 없으면 "name:채널명". */
    val key: String get() = channelKey(channelId, name)
}

/** 채널 즐겨찾기 키. 채널 ID 를 우선하고, 비어 있으면 채널명으로 만든다. */
fun channelKey(channelId: String, channelName: String): String {
    val id = channelId.trim()
    if (id.isNotEmpty()) return id
    val name = channelName.trim()
    return if (name.isEmpty()) "" else "name:$name"
}

/** 즐겨찾기 화면의 서브 탭: [영상] / [채널] */
enum class FavoriteTab(val label: String) {
    VIDEOS("영상"),
    CHANNELS("채널"),
}
