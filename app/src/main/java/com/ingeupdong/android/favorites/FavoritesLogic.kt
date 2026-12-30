package com.ingeupdong.android.favorites

import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region
import com.ingeupdong.android.data.SearchOccurrence
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** 즐겨찾기한 영상 id 집합(랭킹 카드의 별표 채움 여부 판단용). */
fun favoriteVideoIds(videos: List<FavoriteVideo>): Set<String> =
    videos.mapTo(HashSet()) { it.videoId }

/** 즐겨찾기한 채널 키 집합(랭킹 카드의 별표 채움 여부 판단용). */
fun favoriteChannelKeys(channels: List<FavoriteChannel>): Set<String> =
    channels.mapTo(HashSet()) { it.key }

/**
 * 영상 즐겨찾기 토글.
 * 이미 있으면 빼고, 없으면 스냅샷을 맨 앞(최근 저장 순)에 넣는다.
 * videoId 가 비어 있으면 아무것도 하지 않는다.
 */
fun toggleVideoFavorite(
    current: List<FavoriteVideo>,
    item: RankingItem,
    nowMillis: Long,
): List<FavoriteVideo> {
    if (item.videoId.isBlank()) return current
    if (current.any { it.videoId == item.videoId }) {
        return current.filterNot { it.videoId == item.videoId }
    }
    return listOf(FavoriteVideo.snapshotOf(item, nowMillis)) + current
}

/**
 * 채널 즐겨찾기 토글.
 * 이미 있으면 빼고, 없으면 맨 앞(최근 저장 순)에 넣는다.
 * 채널 ID 와 채널명이 모두 비어 있으면 아무것도 하지 않는다.
 */
fun toggleChannelFavorite(
    current: List<FavoriteChannel>,
    channelId: String,
    channelName: String,
    category: String,
    nowMillis: Long,
): List<FavoriteChannel> {
    val key = channelKey(channelId, channelName)
    if (key.isEmpty()) return current
    if (current.any { it.key == key }) {
        return current.filterNot { it.key == key }
    }
    return listOf(
        FavoriteChannel(
            channelId = channelId.trim(),
            name = channelName.trim(),
            category = category.trim(),
            savedAtMillis = nowMillis,
        ),
    ) + current
}

/**
 * 즐겨찾기 채널 하나가 지금 랭킹 데이터(국내/국외 × 주간/월간/일간)에 올려 둔 영상들.
 * 같은 영상이 여러 목록에 있어도 한 건으로 합치고 [occurrences] 에 목록·순위를 모은다.
 * 정렬은 급상승순(시간당 조회수 내림차순 → 조회수 → videoId).
 */
data class ChannelVideoHit(
    val item: RankingItem,
    val occurrences: List<SearchOccurrence>,
) {
    /** 카드에 붙일 뱃지 문구. 예: ["국내 일간 2위", "국내 주간 4위"] */
    val badgeLabels: List<String> get() = occurrences.map { it.label }
}

private fun channelMatches(item: RankingItem, channel: FavoriteChannel): Boolean {
    val id = channel.channelId.trim()
    if (id.isNotEmpty()) return item.channelId.trim() == id
    val name = channel.name.trim()
    return name.isNotEmpty() && item.channelName.trim() == name
}

fun risingVideosForChannel(document: RankingsDocument?, channel: FavoriteChannel): List<ChannelVideoHit> {
    if (document == null) return emptyList()
    val hitByVideo = LinkedHashMap<String, ChannelVideoHit>()
    for (region in Region.entries) {
        val periods = document.regions[region.key]?.periods ?: continue
        for (period in Period.entries) {
            val items = periods[period.key]?.items ?: continue
            items.forEachIndexed { index, item ->
                if (item.videoId.isBlank() || !channelMatches(item, channel)) return@forEachIndexed
                val rank = if (item.rank > 0) item.rank else index + 1
                val occurrence = SearchOccurrence(region = region, period = period, rank = rank, isShort = item.isShort)
                val existing = hitByVideo[item.videoId]
                if (existing == null) {
                    hitByVideo[item.videoId] = ChannelVideoHit(item, listOf(occurrence))
                } else if (existing.occurrences.none { it.region == region && it.period == period }) {
                    hitByVideo[item.videoId] = existing.copy(occurrences = existing.occurrences + occurrence)
                }
            }
        }
    }
    return hitByVideo.values
        .map { hit ->
            hit.copy(
                occurrences = hit.occurrences.sortedWith(
                    compareBy<SearchOccurrence> { it.region.ordinal }
                        .thenBy { it.period.ordinal }
                        .thenBy { it.rank },
                ),
            )
        }
        .sortedWith(
            compareByDescending<ChannelVideoHit> { it.item.viewsPerHour }
                .thenByDescending { it.item.views }
                .thenBy { it.item.videoId },
        )
}

/**
 * 즐겨찾기 목록을 SharedPreferences 에 JSON 문자열로 넣고 꺼내는 순수 변환기.
 * 깨진 값·알 수 없는 필드는 빈 목록/무시로 안전하게 처리한다.
 */
object FavoritesCodec {
    private val json = Json { ignoreUnknownKeys = true }
    private val videosSerializer = ListSerializer(FavoriteVideo.serializer())
    private val channelsSerializer = ListSerializer(FavoriteChannel.serializer())

    fun encodeVideos(videos: List<FavoriteVideo>): String =
        json.encodeToString(videosSerializer, videos)

    fun decodeVideos(raw: String?): List<FavoriteVideo> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(videosSerializer, raw)
                .filter { it.videoId.isNotBlank() }
                .distinctBy { it.videoId }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeChannels(channels: List<FavoriteChannel>): String =
        json.encodeToString(channelsSerializer, channels)

    fun decodeChannels(raw: String?): List<FavoriteChannel> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(channelsSerializer, raw)
                .filter { it.key.isNotEmpty() }
                .distinctBy { it.key }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
