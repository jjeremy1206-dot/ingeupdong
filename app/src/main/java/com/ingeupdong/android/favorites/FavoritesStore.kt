package com.ingeupdong.android.favorites

import android.content.Context
import com.ingeupdong.android.data.RankingItem

/**
 * 회원가입·로그인 없이 기기에만 저장되는 즐겨찾기 저장소(영상 + 채널).
 * SharedPreferences 에 JSON 문자열 두 개(favorite_videos · favorite_channels)로 보관한다.
 * 목록 순서는 최근 저장이 앞이다.
 */
class FavoritesStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadVideos(): List<FavoriteVideo> =
        FavoritesCodec.decodeVideos(prefs.getString(KEY_VIDEOS, null))

    fun loadChannels(): List<FavoriteChannel> =
        FavoritesCodec.decodeChannels(prefs.getString(KEY_CHANNELS, null))

    fun saveVideos(videos: List<FavoriteVideo>) {
        prefs.edit().putString(KEY_VIDEOS, FavoritesCodec.encodeVideos(videos)).commit()
    }

    fun saveChannels(channels: List<FavoriteChannel>) {
        prefs.edit().putString(KEY_CHANNELS, FavoritesCodec.encodeChannels(channels)).commit()
    }

    /** 영상 즐겨찾기 토글 후 새 목록을 돌려준다(이미 있으면 빼고, 없으면 스냅샷 저장). */
    fun toggleVideo(item: RankingItem, nowMillis: Long = System.currentTimeMillis()): List<FavoriteVideo> {
        val updated = toggleVideoFavorite(loadVideos(), item, nowMillis)
        saveVideos(updated)
        return updated
    }

    /** 채널 즐겨찾기 토글 후 새 목록을 돌려준다(이미 있으면 빼고, 없으면 저장). */
    fun toggleChannel(
        channelId: String,
        channelName: String,
        category: String = "",
        nowMillis: Long = System.currentTimeMillis(),
    ): List<FavoriteChannel> {
        val updated = toggleChannelFavorite(loadChannels(), channelId, channelName, category, nowMillis)
        saveChannels(updated)
        return updated
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_VIDEOS)
            .remove(KEY_CHANNELS)
            .commit()
    }

    companion object {
        const val PREFS_NAME = "ingeupdong_favorites_prefs"
        private const val KEY_VIDEOS = "favorite_videos"
        private const val KEY_CHANNELS = "favorite_channels"
    }
}
