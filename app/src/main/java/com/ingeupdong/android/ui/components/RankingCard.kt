package com.ingeupdong.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ingeupdong.android.data.RankChange
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.SortOrder
import com.ingeupdong.android.data.rankChangeOf
import com.ingeupdong.android.ui.theme.IngeupColors
import com.ingeupdong.android.util.formatDuration
import com.ingeupdong.android.util.formatPublishedKr
import com.ingeupdong.android.util.formatViewsKr
import com.ingeupdong.android.util.formatViewsPerHourKr

@Composable
fun RankBadge(rank: Int, modifier: Modifier = Modifier) {
    val highlight = rank in 1..3
    val brush = when (rank) {
        1 -> Brush.linearGradient(listOf(IngeupColors.CoralLight, IngeupColors.CoralDeep))
        2 -> Brush.linearGradient(listOf(Color(0xFFFFA070), Color(0xFFFF743F)))
        3 -> Brush.linearGradient(listOf(Color(0xFFFFC15A), IngeupColors.Gold))
        else -> null
    }
    Box(
        modifier = modifier
            .width(34.dp)
            .height(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .then(
                if (brush != null) Modifier.background(brush) else Modifier.background(IngeupColors.RankPlainBg)
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = rank.toString(),
            color = if (highlight) Color.White else IngeupColors.SubInk,
            fontWeight = if (highlight) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontSize = if (highlight) 16.sp else 14.sp,
        )
    }
}

@Composable
fun RankChangeBadge(item: RankingItem, modifier: Modifier = Modifier) {
    when (val change = rankChangeOf(item)) {
        is RankChange.Up -> Text(
            text = "▲${change.amount}",
            color = IngeupColors.RankUp,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = modifier,
        )
        is RankChange.Down -> Text(
            text = "▼${change.amount}",
            color = IngeupColors.RankDown,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = modifier,
        )
        RankChange.Same -> Text(
            text = "–",
            color = IngeupColors.SubInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = modifier,
        )
        RankChange.New -> Box(
            modifier = modifier
                .clip(RoundedCornerShape(5.dp))
                .background(IngeupColors.Coral)
                .padding(horizontal = 4.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "NEW",
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
        RankChange.Unknown -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RankingCard(
    rank: Int = 0,
    item: RankingItem,
    onClick: (RankingItem) -> Unit,
    modifier: Modifier = Modifier,
    /** 검색 결과 카드처럼 추가로 보여 줄 뱃지 문구 (예: "국내 일간 2위"). */
    badgeLabels: List<String> = emptyList(),
    /** 순위 변동 배지(▲▼–NEW)를 표시할지. 검색 결과에서는 false. */
    showRankChange: Boolean = true,
    /** 순위 배지를 표시할지. false 면 그 자리에 즐겨찾기 별표 배지를 그린다(즐겨찾기 화면). */
    showRank: Boolean = true,
    /** 이 영상이 즐겨찾기에 저장돼 있는지(썸네일 왼쪽 위 별표 채움). */
    isVideoFavorite: Boolean = false,
    /** 영상 즐겨찾기 토글. null 이면 썸네일 별표를 그리지 않는다. */
    onToggleVideoFavorite: ((RankingItem) -> Unit)? = null,
    /** 이 영상의 채널이 즐겨찾기에 저장돼 있는지(채널명 옆 별표 채움). */
    isChannelFavorite: Boolean = false,
    /** 채널 즐겨찾기 토글. null 이면 채널명 옆 별표를 그리지 않는다. */
    onToggleChannelFavorite: ((RankingItem) -> Unit)? = null,
) {
    val context = LocalContext.current
    val imageRequest = remember(item.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(item.thumbnailUrl)
            .crossfade(true)
            .build()
    }
    val durationLabel = item.durationText ?: formatDuration(item.durationSeconds)
    val hourlyLabel = formatViewsPerHourKr(item.viewsPerHour)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick(item) },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = IngeupColors.CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 순위 숫자와 바로 옆(아래)에 직전 수집본 대비 순위 변동 배지를 붙인다.
            // 변동 값은 급상승순 전체 순위 기준 고정이라 필터·정렬을 바꿔도 재계산하지 않는다.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(38.dp),
            ) {
                if (showRank) {
                    RankBadge(rank)
                    if (showRankChange && rankChangeOf(item) != RankChange.Unknown) {
                        Spacer(Modifier.height(2.dp))
                        RankChangeBadge(item)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(IngeupColors.CoralSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = IngeupColors.Coral,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(7.dp))
            Box(
                modifier = Modifier
                    .width(128.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(IngeupColors.ThumbPlaceholder),
            ) {
                if (item.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = "${item.title} 썸네일",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (item.isShort || !durationLabel.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (item.isShort) IngeupColors.Coral else Color(0xCC151515))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (item.isShort) "쇼츠" else durationLabel.orEmpty(),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                // 영상 즐겨찾기 별표: 썸네일 왼쪽 위 모서리. 누르면 카드 열기 없이 즉시 저장/해제된다.
                if (onToggleVideoFavorite != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (isVideoFavorite) Color.White else Color(0x99000000))
                            .clickable { onToggleVideoFavorite(item) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isVideoFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isVideoFavorite) "영상 즐겨찾기 해제" else "영상 즐겨찾기",
                            tint = if (isVideoFavorite) IngeupColors.Coral else Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = IngeupColors.Ink,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badgeLabels.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        badgeLabels.forEach { label ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(IngeupColors.CoralSoft)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = label,
                                    color = IngeupColors.CoralDeep,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.channelName,
                        color = IngeupColors.SubInk,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // 채널 즐겨찾기 별표: 채널명 바로 옆. 누르면 이 영상의 채널을 저장/해제한다.
                    if (onToggleChannelFavorite != null) {
                        Spacer(Modifier.width(2.dp))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onToggleChannelFavorite(item) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isChannelFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (isChannelFavorite) "채널 즐겨찾기 해제" else "채널 즐겨찾기",
                                tint = if (isChannelFavorite) IngeupColors.Coral else IngeupColors.SubInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // 360dp 좁은 화면에서도 영상 길이·"쇼츠" 배지가 0폭으로 세로 꺾이지 않도록
                // 각 항목을 한 줄(softWrap=false) 토큰으로 두고, 한 줄에 다 들어가지 않으면
                // 자연스럽게 다음 줄로 흘려보낸다(FlowRow).
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    CardMetaText(
                        text = formatViewsKr(item.views),
                        color = IngeupColors.Coral,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    CardMetaText(
                        text = "·",
                        color = IngeupColors.SubInk,
                        fontSize = 12.sp,
                    )
                    CardMetaText(
                        text = formatPublishedKr(item.publishedAt),
                        color = IngeupColors.SubInk,
                        fontSize = 12.sp,
                    )
                    if (item.isShort) {
                        CardMetaText(text = "·", color = IngeupColors.SubInk, fontSize = 12.sp)
                        CardMetaText(
                            text = "쇼츠",
                            color = IngeupColors.Coral,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else if (!durationLabel.isNullOrBlank()) {
                        CardMetaText(text = "·", color = IngeupColors.SubInk, fontSize = 12.sp)
                        CardMetaText(
                            text = durationLabel,
                            color = IngeupColors.SubInk,
                            fontSize = 12.sp,
                        )
                    }
                }
                // 왜 급상승인지 한눈에 보이도록 시간당 조회수 증가 속도를 배지로 표시한다.
                if (hourlyLabel.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(IngeupColors.CoralSoft)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "▲ $hourlyLabel",
                            color = IngeupColors.CoralDeep,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 랭킹 카드 메타 줄의 토큰 텍스트.
 * 어느 폭에서도 글자 단위 세로 꺾임이 생기지 않도록 한 줄로만 그린다(maxLines = 1, softWrap = false).
 */
@Composable
private fun CardMetaText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Text(
        text = text,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
    )
}

/** 슬림 필터 칩(높이 28dp) — 기간·영상 구분·카테고리 가로 스크롤용 */
@Composable
fun CompactChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(shape)
            .background(if (selected) IngeupColors.Coral else IngeupColors.CardBg, shape)
            .then(if (selected) Modifier else Modifier.border(1.dp, IngeupColors.Outline, shape))
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else IngeupColors.SubInk,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** 정렬 전환 토글: 급상승순 | 조회수순 */
@Composable
fun SortToggle(
    selected: SortOrder,
    onSelect: (SortOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(IngeupColors.CoralSoft)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SortOrder.entries.forEach { order ->
            val isSelected = order == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) IngeupColors.Coral else Color.Transparent)
                    .clickable { onSelect(order) }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = order.label,
                    color = if (isSelected) Color.White else IngeupColors.SubInk,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}
