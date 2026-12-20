package com.ingeupdong.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.ui.theme.IngeupColors
import com.ingeupdong.android.util.formatDuration
import com.ingeupdong.android.util.formatPublishedKr
import com.ingeupdong.android.util.formatViewsKr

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
fun RankingCard(
    rank: Int,
    item: RankingItem,
    onClick: (RankingItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageRequest = remember(item.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(item.thumbnailUrl)
            .crossfade(true)
            .build()
    }
    val durationLabel = item.durationText ?: formatDuration(item.durationSeconds)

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
            RankBadge(rank)
            Spacer(Modifier.width(9.dp))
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
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.channelName,
                    color = IngeupColors.SubInk,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = formatViewsKr(item.views),
                        color = IngeupColors.Coral,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "·",
                        color = IngeupColors.SubInk,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = formatPublishedKr(item.publishedAt),
                        color = IngeupColors.SubInk,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                    if (item.isShort) {
                        Text(text = "·", color = IngeupColors.SubInk, fontSize = 12.sp)
                        Text(
                            text = "쇼츠",
                            color = IngeupColors.Coral,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else if (!durationLabel.isNullOrBlank()) {
                        Text(text = "·", color = IngeupColors.SubInk, fontSize = 12.sp)
                        Text(
                            text = durationLabel,
                            color = IngeupColors.SubInk,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

/** 필터용 둥근 칩 버튼 (주간/월간/일간, 전체/일반 영상/쇼츠) */
@Composable
fun SelectChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) IngeupColors.Coral else IngeupColors.CardBg, shape)
            .then(if (selected) Modifier else Modifier.border(1.dp, IngeupColors.Outline, shape))
            .clickable { onClick() }
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else IngeupColors.SubInk,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
