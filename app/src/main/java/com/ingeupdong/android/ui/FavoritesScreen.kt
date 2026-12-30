package com.ingeupdong.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.favorites.FavoriteChannel
import com.ingeupdong.android.favorites.FavoriteTab
import com.ingeupdong.android.favorites.FavoriteVideo
import com.ingeupdong.android.favorites.favoriteVideoIds
import com.ingeupdong.android.favorites.risingVideosForChannel
import com.ingeupdong.android.ui.components.RankingCard
import com.ingeupdong.android.ui.theme.IngeupColors
import com.ingeupdong.android.util.formatSavedAtKr

/** 채널 하나에 대해 즐겨찾기 탭에 펼쳐 보여 주는 급상승 영상 최대 개수. */
private const val MAX_CHANNEL_VIDEOS = 10

/**
 * ★ 즐겨찾기 화면 본체.
 * 위의 [영상] / [채널] 서브 탭으로 전환하고, 저장된 항목이 없으면 빈 상태 안내를 보여 준다.
 * - 영상: 저장 시점 스냅샷 카드(최근 저장 순). 썸네일 왼쪽 위 ★를 누르면 해제, 카드를 누르면 유튜브로 연다.
 * - 채널: 즐겨찾기한 채널마다 지금 랭킹 데이터에 있는 급상승 영상을 모아 보여 준다.
 */
@Composable
fun FavoritesContent(
    document: RankingsDocument?,
    videos: List<FavoriteVideo>,
    channels: List<FavoriteChannel>,
    tab: FavoriteTab,
    onTabSelect: (FavoriteTab) -> Unit,
    onVideoClick: (RankingItem) -> Unit,
    onToggleVideo: (RankingItem) -> Unit,
    onToggleChannel: (String, String, String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FavoriteTabToggle(
                selected = tab,
                videoCount = videos.size,
                channelCount = channels.size,
                onSelect = onTabSelect,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "별표를 누르면 저장·해제",
                color = IngeupColors.SubInk,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
        when (tab) {
            FavoriteTab.VIDEOS -> FavoriteVideosList(
                videos = videos,
                onVideoClick = onVideoClick,
                onToggleVideo = onToggleVideo,
            )
            FavoriteTab.CHANNELS -> FavoriteChannelsList(
                document = document,
                channels = channels,
                favoriteVideoIds = remember(videos) { favoriteVideoIds(videos) },
                onVideoClick = onVideoClick,
                onToggleVideo = onToggleVideo,
                onToggleChannel = onToggleChannel,
            )
        }
    }
}

/** [영상 N] | [채널 M] 서브 탭 전환 토글 */
@Composable
private fun FavoriteTabToggle(
    selected: FavoriteTab,
    videoCount: Int,
    channelCount: Int,
    onSelect: (FavoriteTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(IngeupColors.CoralSoft)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FavoriteTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val count = if (tab == FavoriteTab.VIDEOS) videoCount else channelCount
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) IngeupColors.Coral else Color.Transparent)
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tab.label,
                    color = if (isSelected) Color.White else IngeupColors.SubInk,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = count.toString(),
                    color = if (isSelected) Color.White else IngeupColors.SubInk,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FavoriteVideosList(
    videos: List<FavoriteVideo>,
    onVideoClick: (RankingItem) -> Unit,
    onToggleVideo: (RankingItem) -> Unit,
) {
    if (videos.isEmpty()) {
        FavoritesEmptyState(
            title = "아직 즐겨찾기한 영상이 없어요",
            body = "랭킹 카드 썸네일 왼쪽 위의 ☆를 누르면 여기에 모여요.\n랭킹이 바뀌어 목록에서 사라진 영상도 다시 볼 수 있어요.",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "fav_video_summary") {
            Text(
                text = "즐겨찾기한 영상 ${videos.size}개 · 최근 저장 순",
                color = IngeupColors.Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
            )
        }
        itemsIndexed(
            items = videos,
            key = { _, fav -> "fav_video_${fav.videoId}" },
        ) { _, fav ->
            val item = remember(fav) { fav.toRankingItem() }
            RankingCard(
                item = item,
                onClick = onVideoClick,
                showRank = false,
                showRankChange = false,
                badgeLabels = listOf(formatSavedAtKr(fav.savedAtMillis)),
                isVideoFavorite = true,
                onToggleVideoFavorite = onToggleVideo,
            )
        }
    }
}

@Composable
private fun FavoriteChannelsList(
    document: RankingsDocument?,
    channels: List<FavoriteChannel>,
    favoriteVideoIds: Set<String>,
    onVideoClick: (RankingItem) -> Unit,
    onToggleVideo: (RankingItem) -> Unit,
    onToggleChannel: (String, String, String) -> Unit,
) {
    if (channels.isEmpty()) {
        FavoritesEmptyState(
            title = "아직 즐겨찾기한 채널이 없어요",
            body = "랭킹 카드의 채널명 옆 ☆를 누르면 여기에 모여요.\n즐겨찾기한 채널의 지금 급상승 영상을 한데 모아 보여 드려요.",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "fav_channel_summary") {
            Text(
                text = "즐겨찾기한 채널 ${channels.size}개 · 지금 랭킹의 급상승 영상",
                color = IngeupColors.Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
            )
        }
        channels.forEach { channel ->
            val hits = risingVideosForChannel(document, channel)
            item(key = "fav_channel_${channel.key}") {
                FavoriteChannelHeader(
                    channel = channel,
                    videoCount = hits.size,
                    onUnfavorite = { onToggleChannel(channel.channelId, channel.name, channel.category) },
                )
            }
            if (hits.isEmpty()) {
                item(key = "fav_channel_empty_${channel.key}") {
                    Text(
                        text = "지금 랭킹(국내·국외 · 일간/주간/월간)에 이 채널의 영상이 없어요. 다음 갱신 때 다시 확인해 주세요.",
                        color = IngeupColors.SubInk,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    )
                }
            } else {
                itemsIndexed(
                    items = hits.take(MAX_CHANNEL_VIDEOS),
                    key = { _, hit -> "fav_channel_video_${channel.key}_${hit.item.videoId}" },
                ) { index, hit ->
                    RankingCard(
                        rank = index + 1,
                        item = hit.item,
                        onClick = onVideoClick,
                        showRankChange = false,
                        badgeLabels = hit.badgeLabels,
                        isVideoFavorite = hit.item.videoId in favoriteVideoIds,
                        onToggleVideoFavorite = onToggleVideo,
                    )
                }
                if (hits.size > MAX_CHANNEL_VIDEOS) {
                    item(key = "fav_channel_more_${channel.key}") {
                        Text(
                            text = "외 ${hits.size - MAX_CHANNEL_VIDEOS}개 영상은 위 탭의 국내·국외 랭킹에서 볼 수 있어요.",
                            color = IngeupColors.SubInk,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 즐겨찾기한 채널 한 줄: 채널명 · 현재 급상승 영상 수 · ★ 해제 버튼 */
@Composable
private fun FavoriteChannelHeader(
    channel: FavoriteChannel,
    videoCount: Int,
    onUnfavorite: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(IngeupColors.CardBg)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name.ifBlank { "이름 없는 채널" },
                color = IngeupColors.Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (videoCount > 0) "지금 급상승 영상 ${videoCount}개" else "지금 랭킹에 영상 없음",
                color = if (videoCount > 0) IngeupColors.CoralDeep else IngeupColors.SubInk,
                fontSize = 11.5.sp,
                fontWeight = if (videoCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
            )
        }
        IconButton(onClick = onUnfavorite, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "채널 즐겨찾기 해제",
                tint = IngeupColors.Coral,
            )
        }
    }
}

/** 즐겨찾기 탭 빈 상태 안내 */
@Composable
private fun FavoritesEmptyState(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.StarBorder,
            contentDescription = null,
            tint = IngeupColors.CoralLight,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = IngeupColors.Ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            color = IngeupColors.SubInk,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
    }
}
