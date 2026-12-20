package com.ingeupdong.android.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ingeupdong.android.BuildConfig
import com.ingeupdong.android.R
import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region
import com.ingeupdong.android.data.VideoType
import com.ingeupdong.android.data.channelCount
import com.ingeupdong.android.data.countByType
import com.ingeupdong.android.data.selectRankings
import com.ingeupdong.android.ui.components.RankingCard
import com.ingeupdong.android.ui.components.SelectChip
import com.ingeupdong.android.ui.theme.IngeupColors
import com.ingeupdong.android.util.formatUpdatedAtKr
import com.ingeupdong.android.util.formatUpdatedShortKr
import com.ingeupdong.android.util.youtubeUrlFor

@Composable
fun InguepDongApp(viewModel: RankingViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        containerColor = IngeupColors.Bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            HeaderBar(
                refreshing = state.refreshing,
                onRefresh = viewModel::refresh,
                onInfo = viewModel::openInfo,
            )
            RegionSegment(selected = state.region, onSelect = viewModel::selectRegion)
            FilterSection(
                period = state.period,
                videoType = state.videoType,
                onPeriod = viewModel::selectPeriod,
                onVideoType = viewModel::selectVideoType,
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when {
                    state.loading && state.document == null -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = IngeupColors.Coral,
                        )
                    }
                    state.document == null -> {
                        EmptyState(
                            refreshing = state.refreshing,
                            onRetry = viewModel::refresh,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    else -> {
                        RankingList(
                            state = state,
                            document = state.document!!,
                            onItemClick = { item -> openYouTube(context, item) },
                            onInfo = viewModel::openInfo,
                        )
                    }
                }
            }
        }
    }

    if (state.infoVisible) {
        InfoDialog(state = state, onClose = viewModel::closeInfo, onRefresh = viewModel::refresh)
    }
}

@Composable
private fun HeaderBar(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onInfo: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand_logo),
            contentDescription = "인급동 로고",
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "인급동",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = IngeupColors.Ink,
            )
            Text(
                text = "유튜브 인기 급상승 랭킹",
                fontSize = 12.sp,
                color = IngeupColors.SubInk,
            )
        }
        IconButton(onClick = onRefresh, enabled = !refreshing) {
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = IngeupColors.Coral,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "새로고침",
                    tint = IngeupColors.Coral,
                )
            }
        }
        IconButton(onClick = onInfo) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "정보 및 데이터 기준",
                tint = IngeupColors.SubInk,
            )
        }
    }
}

@Composable
private fun RegionSegment(
    selected: Region,
    onSelect: (Region) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(IngeupColors.CoralSoft)
            .padding(4.dp),
    ) {
        Region.entries.forEach { region ->
            val isSelected = region == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSelected) IngeupColors.Coral else Color.Transparent)
                    .clickable { onSelect(region) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = region.label,
                    color = if (isSelected) Color.White else IngeupColors.SubInk,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun FilterSection(
    period: Period,
    videoType: VideoType,
    onPeriod: (Period) -> Unit,
    onVideoType: (VideoType) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "기간",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = IngeupColors.SubInk,
                modifier = Modifier.width(38.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Period.entries.forEach { p ->
                    SelectChip(
                        text = p.label,
                        selected = p == period,
                        onClick = { onPeriod(p) },
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "영상",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = IngeupColors.SubInk,
                modifier = Modifier.width(38.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoType.entries.forEach { t ->
                    SelectChip(
                        text = t.label,
                        selected = t == videoType,
                        onClick = { onVideoType(t) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RankingList(
    state: RankingUiState,
    document: RankingsDocument,
    onItemClick: (RankingItem) -> Unit,
    onInfo: () -> Unit,
) {
    val items = selectRankings(document, state.region, state.period, state.videoType)
    val counts = countByType(document, state.region, state.period)

    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "이 조건의 랭킹 영상이 아직 없어요.",
                color = IngeupColors.SubInk,
                fontSize = 14.sp,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "summary_${state.region.key}_${state.period.key}") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${state.region.label} ${state.period.label} · 전체 ${counts.first}개 (일반 ${counts.second} · 쇼츠 ${counts.third})",
                    color = IngeupColors.SubInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatUpdatedShortKr(document.updatedAt)} 기준",
                    color = IngeupColors.SubInk,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
        itemsIndexed(
            items = items,
            key = { _, item -> "${state.region.key}_${state.period.key}_${state.videoType.key}_${item.videoId}" },
        ) { index, item ->
            RankingCard(
                rank = index + 1,
                item = item,
                onClick = onItemClick,
            )
        }
        item(key = "footer_${state.region.key}_${state.period.key}") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp)
                    .clickable { onInfo() },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "데이터 기준: YouTube 공개 채널 RSS·채널 페이지에서 수집한 실제 조회수",
                    color = IngeupColors.SubInk,
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "조회수는 수집 시점 기준이며 이후 달라질 수 있습니다 · 탭하여 자세히 보기",
                    color = IngeupColors.SubInk,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(
    refreshing: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "랭킹 데이터를 불러오지 못했어요",
            color = IngeupColors.Ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "네트워크 연결을 확인한 뒤 다시 시도해 주세요.",
            color = IngeupColors.SubInk,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onRetry,
            enabled = !refreshing,
            colors = ButtonDefaults.buttonColors(containerColor = IngeupColors.Coral),
        ) {
            Text(if (refreshing) "불러오는 중…" else "다시 시도")
        }
    }
}

@Composable
private fun InfoDialog(
    state: RankingUiState,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
) {
    val document = state.document
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = IngeupColors.CardBg,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_brand_logo),
                        contentDescription = null,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "인급동 v${BuildConfig.VERSION_NAME}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = IngeupColors.Ink,
                        )
                        Text(
                            text = "유튜브 인기 급상승 랭킹",
                            fontSize = 12.sp,
                            color = IngeupColors.SubInk,
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "닫기",
                            tint = IngeupColors.SubInk,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = IngeupColors.Outline)
                Spacer(Modifier.height(14.dp))

                if (document != null) {
                    InfoSection(title = "데이터 갱신 시각") {
                        Text(
                            text = formatUpdatedAtKr(document.updatedAt) + " (KST)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = IngeupColors.Ink,
                        )
                        Text(
                            text = "현재 표시: ${state.source.label}",
                            fontSize = 12.sp,
                            color = IngeupColors.SubInk,
                        )
                    }
                    InfoSection(title = "수집 채널") {
                        Text(
                            text = "국내 ${channelCount(document, Region.DOMESTIC)}곳 · 국외 ${channelCount(document, Region.GLOBAL)}곳",
                            fontSize = 13.5.sp,
                            color = IngeupColors.Ink,
                        )
                    }
                    InfoSection(title = "데이터 기준") {
                        Text(
                            text = "일간 = 최근 48시간 · 주간 = 최근 7일 · 월간 = 최근 30일 안에 업로드된 영상 중 조회수 상위",
                            fontSize = 13.sp,
                            color = IngeupColors.Ink,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = document.basisNote,
                            fontSize = 12.5.sp,
                            color = IngeupColors.SubInk,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "일부 영상의 조회수는 YouTube 채널 화면에 '만'·'억' 단위로 반올림 표시된 값을 기준으로 정렬했으며, 정확한 수치는 YouTube 앱에서 확인할 수 있습니다.",
                            fontSize = 11.5.sp,
                            color = IngeupColors.SubInk,
                            lineHeight = 17.sp,
                        )
                    }
                    InfoSection(title = "원격 피드") {
                        Text(
                            text = document.remoteFeedUrl,
                            fontSize = 11.sp,
                            color = IngeupColors.SubInk,
                        )
                        Text(
                            text = "원격 피드가 없거나 연결할 수 없으면 앱에 내장된 데이터를 그대로 보여 줍니다.",
                            fontSize = 11.5.sp,
                            color = IngeupColors.SubInk,
                            lineHeight = 17.sp,
                        )
                    }
                } else {
                    Text(
                        text = "아직 표시할 데이터가 없습니다.",
                        fontSize = 13.sp,
                        color = IngeupColors.SubInk,
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onRefresh, enabled = !state.refreshing) {
                        Text(
                            text = if (state.refreshing) "새로고침 중…" else "새로고침",
                            color = IngeupColors.Coral,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = IngeupColors.Coral),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("닫기", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoSection(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = IngeupColors.Coral,
        )
        Spacer(Modifier.height(4.dp))
        content()
    }
}

private fun openYouTube(context: Context, item: RankingItem) {
    val url = youtubeUrlFor(item)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        // 유튜브 앱/브라우저가 없는 환경이면 아무 일도 하지 않는다.
    }
}
