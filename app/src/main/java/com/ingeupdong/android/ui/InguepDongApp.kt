package com.ingeupdong.android.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import com.ingeupdong.android.data.SortOrder
import com.ingeupdong.android.data.VideoType
import com.ingeupdong.android.data.availableCategories
import com.ingeupdong.android.data.channelCount
import com.ingeupdong.android.data.domesticCategories
import com.ingeupdong.android.data.searchRankings
import com.ingeupdong.android.data.selectRankings
import com.ingeupdong.android.favorites.FavoriteTab
import com.ingeupdong.android.favorites.channelKey
import com.ingeupdong.android.favorites.favoriteChannelKeys
import com.ingeupdong.android.favorites.favoriteVideoIds
import com.ingeupdong.android.notifications.NewTopNotifier
import com.ingeupdong.android.notifications.NotificationTarget
import com.ingeupdong.android.ui.components.AdBanner
import com.ingeupdong.android.ui.components.CompactChip
import com.ingeupdong.android.ui.components.RankingCard
import com.ingeupdong.android.ui.components.SortToggle
import com.ingeupdong.android.ui.theme.IngeupColors
import com.ingeupdong.android.util.AppLinks
import com.ingeupdong.android.util.formatUpdatedAtKr
import com.ingeupdong.android.util.formatUpdatedShortKr
import com.ingeupdong.android.util.staleDataBannerText
import com.ingeupdong.android.util.youtubeSearchUrl
import com.ingeupdong.android.util.youtubeUrlFor
import java.time.Instant

@Composable
fun InguepDongApp(
    viewModel: RankingViewModel = viewModel(),
    navTarget: NotificationTarget? = null,
    onNavTargetHandled: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current

    // 알림을 탭해 앱이 열리면 해당 화면(국내/국외 · 일간, 관심 카테고리 알림이면 국내 일간 + 카테고리 필터)으로 이동한다.
    LaunchedEffect(navTarget) {
        val target = navTarget ?: return@LaunchedEffect
        viewModel.applyNotificationTarget(target.region, target.period, target.category)
        onNavTargetHandled()
    }

    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeMessage()
        }
    }

    InguepDongScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onRefresh = viewModel::refresh,
        onInfo = viewModel::openInfo,
        onCloseInfo = viewModel::closeInfo,
        onSelectRegion = viewModel::selectRegion,
        onSelectPeriod = viewModel::selectPeriod,
        onSelectVideoType = viewModel::selectVideoType,
        onSelectCategory = viewModel::selectCategory,
        onSelectSortOrder = viewModel::selectSortOrder,
        onItemClick = { item -> openYouTube(context, item) },
        onNewTopNotificationChange = viewModel::setNewTopNotificationEnabled,
        onNotificationPermissionDenied = viewModel::onNotificationPermissionDenied,
        onInterestCategoryToggle = viewModel::setInterestCategoryEnabled,
        onInterestPermissionDenied = viewModel::onInterestNotificationPermissionDenied,
        onSearch = viewModel::openSearch,
        onCloseSearch = viewModel::closeSearch,
        onSearchQueryChange = viewModel::setSearchQuery,
        onYoutubeSearch = { query -> openExternalUrl(context, youtubeSearchUrl(query)) },
        onSelectFavorites = viewModel::openFavorites,
        onCloseFavorites = viewModel::closeFavorites,
        onSelectFavoriteTab = viewModel::selectFavoriteTab,
        onToggleVideoFavorite = viewModel::toggleVideoFavorite,
        onToggleChannelFavorite = viewModel::toggleChannelFavorite,
        showAd = true,
    )
}

/**
 * InguepDongApp 의 화면 본체.
 * 상태([state])와 콜백을 인자로 받아 ViewModel 없이도 그대로 렌더할 수 있다(미리보기·JVM 스크린샷 렌더러용).
 * [showAd] 를 false 로 두면 하단 AdMob 배너 영역을 아예 그리지 않는다.
 */
@Composable
fun InguepDongScreen(
    state: RankingUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onRefresh: () -> Unit = {},
    onInfo: () -> Unit = {},
    onCloseInfo: () -> Unit = {},
    onSelectRegion: (Region) -> Unit = {},
    onSelectPeriod: (Period) -> Unit = {},
    onSelectVideoType: (VideoType) -> Unit = {},
    onSelectCategory: (String?) -> Unit = {},
    onSelectSortOrder: (SortOrder) -> Unit = {},
    onItemClick: (RankingItem) -> Unit = {},
    onNewTopNotificationChange: (Boolean) -> Unit = {},
    onNotificationPermissionDenied: () -> Unit = {},
    onInterestCategoryToggle: (String, Boolean) -> Unit = { _, _ -> },
    onInterestPermissionDenied: () -> Unit = {},
    onSearch: () -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onYoutubeSearch: (String) -> Unit = {},
    onSelectFavorites: () -> Unit = {},
    onCloseFavorites: () -> Unit = {},
    onSelectFavoriteTab: (FavoriteTab) -> Unit = {},
    onToggleVideoFavorite: (RankingItem) -> Unit = {},
    onToggleChannelFavorite: (String, String, String) -> Unit = { _, _, _ -> },
    showAd: Boolean = true,
) {
    // 검색 화면에서 기기 뒤로 가기를 누르면 검색을 닫고 랭킹 화면으로 돌아간다.
    BackHandler(enabled = state.searchVisible) { onCloseSearch() }
    // 즐겨찾기 화면에서 기기 뒤로 가기를 누르면 랭킹 화면으로 돌아간다.
    BackHandler(enabled = !state.searchVisible && state.favoritesVisible) { onCloseFavorites() }
    val favoriteVideoIdSet = remember(state.favoriteVideos) { favoriteVideoIds(state.favoriteVideos) }
    val favoriteChannelKeySet = remember(state.favoriteChannels) { favoriteChannelKeys(state.favoriteChannels) }
    Scaffold(
        containerColor = IngeupColors.Bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // 상단 고정 영역은 로고 헤더와 국내|국외 세그먼트뿐 — 나머지 필터는 목록 머리말에 넣어
            // 아래로 스크롤하면 접히고 본문 카드가 화면을 넓게 쓴다.
            HeaderBar(
                refreshing = state.refreshing,
                searching = state.searchVisible,
                onSearch = onSearch,
                onRefresh = onRefresh,
                onInfo = onInfo,
            )
            if (state.searchVisible) {
                SearchInputBar(
                    query = state.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onClose = onCloseSearch,
                )
            } else {
                TopSegment(
                    selectedRegion = state.region,
                    favoritesSelected = state.favoritesVisible,
                    onSelectRegion = onSelectRegion,
                    onSelectFavorites = onSelectFavorites,
                )
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when {
                    state.searchVisible -> {
                        SearchContent(
                            document = state.document,
                            query = state.searchQuery,
                            onItemClick = onItemClick,
                            onYoutubeSearch = onYoutubeSearch,
                            favoriteVideoIds = favoriteVideoIdSet,
                            favoriteChannelKeys = favoriteChannelKeySet,
                            onToggleVideoFavorite = onToggleVideoFavorite,
                            onToggleChannelFavorite = onToggleChannelFavorite,
                        )
                    }
                    state.favoritesVisible -> {
                        FavoritesContent(
                            document = state.document,
                            videos = state.favoriteVideos,
                            channels = state.favoriteChannels,
                            tab = state.favoriteTab,
                            onTabSelect = onSelectFavoriteTab,
                            onVideoClick = onItemClick,
                            onToggleVideo = onToggleVideoFavorite,
                            onToggleChannel = onToggleChannelFavorite,
                        )
                    }
                    state.loading && state.document == null -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = IngeupColors.Coral,
                        )
                    }
                    state.document == null -> {
                        EmptyState(
                            refreshing = state.refreshing,
                            onRetry = onRefresh,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    else -> {
                        RankingList(
                            state = state,
                            document = state.document!!,
                            onItemClick = onItemClick,
                            onInfo = onInfo,
                            onPeriod = onSelectPeriod,
                            onVideoType = onSelectVideoType,
                            onCategory = onSelectCategory,
                            onSortOrder = onSelectSortOrder,
                            favoriteVideoIds = favoriteVideoIdSet,
                            favoriteChannelKeys = favoriteChannelKeySet,
                            onToggleVideoFavorite = onToggleVideoFavorite,
                            onToggleChannelFavorite = onToggleChannelFavorite,
                        )
                    }
                }
            }
            // 화면 최하단 고정 Google AdMob 띠 배너(콘텐츠 영역은 weight(1f) 로 위 공간만 사용).
            if (showAd) {
                AdBanner()
            }
        }
    }

    if (state.infoVisible) {
        InfoDialog(
            state = state,
            onClose = onCloseInfo,
            onRefresh = onRefresh,
            onNewTopNotificationChange = onNewTopNotificationChange,
            onNotificationPermissionDenied = onNotificationPermissionDenied,
            onInterestCategoryToggle = onInterestCategoryToggle,
            onInterestPermissionDenied = onInterestPermissionDenied,
        )
    }
}

@Composable
private fun HeaderBar(
    refreshing: Boolean,
    searching: Boolean,
    onSearch: () -> Unit,
    onRefresh: () -> Unit,
    onInfo: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand_logo),
            contentDescription = "인급동 로고",
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "인급동",
                fontSize = 20.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = IngeupColors.Ink,
            )
            Text(
                text = "인기 급상승 랭킹",
                fontSize = 11.sp,
                color = IngeupColors.SubInk,
            )
        }
        IconButton(onClick = onSearch, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "검색",
                tint = if (searching) IngeupColors.Coral else IngeupColors.SubInk,
            )
        }
        IconButton(onClick = onRefresh, enabled = !refreshing, modifier = Modifier.size(40.dp)) {
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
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
        IconButton(onClick = onInfo, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "정보 및 데이터 기준",
                tint = IngeupColors.SubInk,
            )
        }
    }
}

/**
 * 상단 탭 세그먼트: 국내 | 국외 | ★ 즐겨찾기.
 * ★ 즐겨찾기를 누르면 랭킹 필터 대신 즐겨찾기 화면([영상]/[채널])이 열리고,
 * 국내/국외를 누르면 즐겨찾기를 닫고 해당 랭킹으로 돌아간다.
 */
@Composable
private fun TopSegment(
    selectedRegion: Region,
    favoritesSelected: Boolean,
    onSelectRegion: (Region) -> Unit,
    onSelectFavorites: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(IngeupColors.CoralSoft)
            .padding(3.dp),
    ) {
        Region.entries.forEach { region ->
            val isSelected = !favoritesSelected && region == selectedRegion
            TopSegmentCell(
                text = region.label,
                selected = isSelected,
                onClick = { onSelectRegion(region) },
                modifier = Modifier.weight(1f),
            )
        }
        TopSegmentCell(
            text = "★ 즐겨찾기",
            selected = favoritesSelected,
            onClick = onSelectFavorites,
            modifier = Modifier.weight(1.25f),
        )
    }
}

@Composable
private fun TopSegmentCell(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) IngeupColors.Coral else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else IngeupColors.SubInk,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 14.sp,
            maxLines = 1,
        )
    }
}

/**
 * 검색 입력창. 상단 헤더 아래에서 국내|국외 세그먼트 대신 보이고, 검색 화면을 열면 자동으로 포커스된다.
 */
@Composable
private fun SearchInputBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
            // 포커스 요청을 할 수 없는 환경(미리보기 등)이면 입력창만 그대로 둔다.
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "검색 닫기",
                tint = IngeupColors.SubInk,
            )
        }
        Spacer(Modifier.width(2.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            singleLine = true,
            placeholder = {
                Text(
                    text = "영상 제목 · 채널명 검색",
                    fontSize = 14.sp,
                    color = IngeupColors.SubInk,
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "검색어 지우기",
                            tint = IngeupColors.SubInk,
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { focusManager.clearFocus() },
            ),
            shape = RoundedCornerShape(14.dp),
            textStyle = TextStyle(fontSize = 15.sp, color = IngeupColors.Ink),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = IngeupColors.Coral,
                unfocusedBorderColor = IngeupColors.Outline,
                cursorColor = IngeupColors.Coral,
                focusedContainerColor = IngeupColors.CardBg,
                unfocusedContainerColor = IngeupColors.CardBg,
            ),
        )
    }
}

/**
 * 검색 결과 화면. 현재 보고 있는 탭과 무관하게 수집된 전체 랭킹 데이터
 * (국내/국외 · 주간/월간/일간 · 일반/쇼츠)에서 제목·채널명으로 찾는다.
 * 결과가 없으면 안내 문구와 "유튜브에서 바로 검색하기" 버튼을 보여 준다.
 */
@Composable
private fun SearchContent(
    document: RankingsDocument?,
    query: String,
    onItemClick: (RankingItem) -> Unit,
    onYoutubeSearch: (String) -> Unit,
    favoriteVideoIds: Set<String>,
    favoriteChannelKeys: Set<String>,
    onToggleVideoFavorite: (RankingItem) -> Unit,
    onToggleChannelFavorite: (String, String, String) -> Unit,
) {
    val trimmed = query.trim()
    val hits = remember(document, trimmed) { searchRankings(document, trimmed) }
    when {
        trimmed.isEmpty() -> SearchMessage(
            title = "영상 제목이나 채널명으로 찾아보세요",
            body = "국내·국외, 일간·주간·월간, 일반·쇼츠 전체 랭킹 데이터에서 한 번에 찾아 드려요.",
        )
        hits.isEmpty() -> SearchNoResult(query = trimmed, onYoutubeSearch = onYoutubeSearch)
        else -> {
            val listState = rememberLazyListState()
            LaunchedEffect(trimmed) { listState.scrollToItem(0) }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "search_summary") {
                    Text(
                        text = "\"$trimmed\" 검색 결과 ${hits.size}개 · 국내/국외 · 일간/주간/월간 · 일반/쇼츠 전체 랭킹에서",
                        color = IngeupColors.Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                }
                itemsIndexed(
                    items = hits,
                    key = { _, hit -> "search_${hit.item.videoId}" },
                ) { index, hit ->
                    RankingCard(
                        rank = index + 1,
                        item = hit.item,
                        onClick = onItemClick,
                        badgeLabels = hit.badgeLabels,
                        showRankChange = false,
                        isVideoFavorite = hit.item.videoId in favoriteVideoIds,
                        onToggleVideoFavorite = onToggleVideoFavorite,
                        isChannelFavorite = channelKey(hit.item.channelId, hit.item.channelName) in favoriteChannelKeys,
                        onToggleChannelFavorite = { clicked ->
                            onToggleChannelFavorite(clicked.channelId, clicked.channelName, clicked.category)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchMessage(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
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

@Composable
private fun SearchNoResult(query: String, onYoutubeSearch: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "\"$query\"에 대한 검색 결과가 없어요",
            color = IngeupColors.Ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "지금 수집된 랭킹 데이터(국내·국외 · 일간/주간/월간 · 일반/쇼츠)에 해당 영상이나 채널이 없어요.\n유튜브에서 직접 검색해 보세요.",
            color = IngeupColors.SubInk,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = { onYoutubeSearch(query) },
            colors = ButtonDefaults.buttonColors(containerColor = IngeupColors.Coral),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("유튜브에서 바로 검색하기", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RankingList(
    state: RankingUiState,
    document: RankingsDocument,
    onItemClick: (RankingItem) -> Unit,
    onInfo: () -> Unit,
    onPeriod: (Period) -> Unit,
    onVideoType: (VideoType) -> Unit,
    onCategory: (String?) -> Unit,
    onSortOrder: (SortOrder) -> Unit,
    favoriteVideoIds: Set<String>,
    favoriteChannelKeys: Set<String>,
    onToggleVideoFavorite: (RankingItem) -> Unit,
    onToggleChannelFavorite: (String, String, String) -> Unit,
) {
    val items = selectRankings(
        document, state.region, state.period, state.videoType, state.category, state.sortOrder,
    )
    val categories = availableCategories(document, state.region, state.period, state.videoType)
    val listState = rememberLazyListState()

    // 국내/국외를 바꾸거나 알림 탭으로 이동하면 목록 맨 위(필터 머리말)부터 다시 보여 준다.
    LaunchedEffect(state.region, state.period, state.navNonce) { listState.scrollToItem(0) }

    // 갱신이 12시간 이상 늦어진 데이터(원격 피드·내장 데이터 모두)면 목록 맨 위에 얇은 안내 배너를 보여 준다.
    val staleNotice = staleDataBannerText(document.updatedAt, Instant.now())

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (staleNotice != null) {
            item(key = "stale_data_banner") {
                StaleDataBanner(text = staleNotice)
            }
        }
        item(key = "filters_${state.region.key}") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CompactChipRow(label = "기간") {
                    Period.entries.forEach { p ->
                        CompactChip(
                            text = p.label,
                            selected = p == state.period,
                            onClick = { onPeriod(p) },
                        )
                    }
                }
                CompactChipRow(label = "영상") {
                    VideoType.entries.forEach { t ->
                        CompactChip(
                            text = t.label,
                            selected = t == state.videoType,
                            onClick = { onVideoType(t) },
                        )
                    }
                }
                CategoryChipRow(
                    categories = categories,
                    selected = state.category,
                    onSelect = onCategory,
                )
            }
        }
        item(key = "summary_${state.region.key}_${state.period.key}_${state.videoType.key}_${state.category ?: "all"}") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val categoryLabel = state.category ?: "전체"
                    Text(
                        text = "${state.region.label} ${state.period.label} · $categoryLabel ${items.size}개",
                        color = IngeupColors.Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "일반 ${items.count { !it.isShort }} · 쇼츠 ${items.count { it.isShort }} · " +
                            "${formatUpdatedShortKr(document.updatedAt)} 기준",
                        color = IngeupColors.SubInk,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                SortToggle(selected = state.sortOrder, onSelect = onSortOrder)
            }
        }
        if (items.isEmpty()) {
            item(key = "empty_${state.region.key}_${state.period.key}_${state.videoType.key}_${state.category ?: "all"}") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "이 조건의 랭킹 영상이 아직 없어요.",
                        color = IngeupColors.SubInk,
                        fontSize = 14.sp,
                    )
                }
            }
        } else {
            itemsIndexed(
                items = items,
                key = { _, item -> "${state.region.key}_${state.period.key}_${state.videoType.key}_${item.videoId}" },
            ) { index, item ->
                RankingCard(
                    rank = index + 1,
                    item = item,
                    onClick = onItemClick,
                    isVideoFavorite = item.videoId in favoriteVideoIds,
                    onToggleVideoFavorite = onToggleVideoFavorite,
                    isChannelFavorite = channelKey(item.channelId, item.channelName) in favoriteChannelKeys,
                    onToggleChannelFavorite = { clicked ->
                        onToggleChannelFavorite(clicked.channelId, clicked.channelName, clicked.category)
                    },
                )
            }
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
                    text = "급상승순 = 최근 기준 관측 대비 시간당 조회수 증가량 · 수집 시점 기준 · 탭하여 자세히 보기",
                    color = IngeupColors.SubInk,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * 갱신이 12시간 이상 늦어진 데이터를 표시 중일 때 목록 맨 위에 놓이는 얇은 안내 배너.
 * 눌러도 아무 동작이 없다(클릭 처리 없음). 새로고침 버튼은 헤더의 기존 위치 그대로 둔다.
 */
@Composable
private fun StaleDataBanner(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(IngeupColors.CoralSoft)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = IngeupColors.CoralDeep,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = IngeupColors.CoralDeep,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 라벨 + 슬림 칩 한 줄 (기간·영상 구분) */
@Composable
private fun CompactChipRow(
    label: String,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = IngeupColors.SubInk,
            modifier = Modifier.width(30.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

/** 카테고리 필터 칩을 한 줄 가로 스크롤로 표시 (전체 + 데이터에 있는 카테고리) */
@Composable
private fun CategoryChipRow(
    categories: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "category_all") {
            CompactChip(
                text = "전체",
                selected = selected == null,
                onClick = { onSelect(null) },
            )
        }
        items(categories, key = { "category_$it" }) { category ->
            CompactChip(
                text = category,
                selected = selected == category,
                onClick = { onSelect(if (selected == category) null else category) },
            )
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
    onNewTopNotificationChange: (Boolean) -> Unit,
    onNotificationPermissionDenied: () -> Unit,
    onInterestCategoryToggle: (String, Boolean) -> Unit,
    onInterestPermissionDenied: () -> Unit,
) {
    val document = state.document
    val context = androidx.compose.ui.platform.LocalContext.current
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
                            text = "인기 급상승 랭킹",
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
                            text = "일간 = 최근 48시간 · 주간 = 최근 7일 · 월간 = 최근 30일 안에 업로드된 영상 중 상위",
                            fontSize = 13.sp,
                            color = IngeupColors.Ink,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "급상승순(기본) = 시간당 조회수 내림차순 · 조회수순 = 누적 조회수 내림차순",
                            fontSize = 12.5.sp,
                            color = IngeupColors.Ink,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "시간당 조회수는 정확한 조회수의 직전 기준 관측 대비 실제 증가량(증가 조회수 ÷ 경과 시간, 최소 1시간 간격)으로 계산합니다. 간격이 1시간 미만이면 직전에 측정한 증가 속도를 그대로 쓰고, 기준 관측이 없거나 신규 영상이거나 조회수가 줄어들면 조회수 ÷ (업로드 후 경과시간 + 2시간)으로 계산합니다. 반올림 표시(근사 조회수) 영상은 증가량 계산에서 제외하고 항상 이 평균 방식으로 계산합니다.",
                            fontSize = 12.5.sp,
                            color = IngeupColors.Ink,
                            lineHeight = 18.sp,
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
                            text = "카테고리 칩에서 예능·토크, 이슈·정보, 먹방·일상, 여행, 게임, 스포츠·기타, 음악 등으로 골라 볼 수 있습니다. 일부 영상의 조회수는 YouTube 채널 화면에 '만'·'억' 단위로 반올림 표시된 값이어서 정확한 수치는 YouTube 앱에서 확인할 수 있습니다.",
                            fontSize = 11.5.sp,
                            color = IngeupColors.SubInk,
                            lineHeight = 17.sp,
                        )
                    }
                    NotificationSettingsSection(
                        enabled = state.newTopNotificationEnabled,
                        notice = state.notificationNotice,
                        onToggle = onNewTopNotificationChange,
                        onPermissionDenied = onNotificationPermissionDenied,
                    )
                    InterestCategorySettingsSection(
                        categories = domesticCategories(document),
                        selected = state.interestCategories,
                        notice = state.interestNotice,
                        onToggle = onInterestCategoryToggle,
                        onPermissionDenied = onInterestPermissionDenied,
                    )
                    InfoSection(title = "원격 피드") {
                        Text(
                            text = document.remoteFeedUrl,
                            fontSize = 11.sp,
                            color = IngeupColors.SubInk,
                        )
                        Text(
                            text = "하루 4번(KST 09·15·21·03시) 자동 수집되며, 원격 피드가 없거나 연결할 수 없으면 앱에 내장된 데이터를 그대로 보여 줍니다.",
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

                Spacer(Modifier.height(2.dp))
                InfoSection(title = "광고·개인정보") {
                    Text(
                        text = "하단에는 무료 운영을 위한 Google AdMob 배너 광고가 표시됩니다. 앱은 회원가입·로그인 없이 개인정보를 직접 수집하지 않으며, 자세한 내용은 개인정보처리방침에서 확인할 수 있습니다.",
                        fontSize = 11.5.sp,
                        color = IngeupColors.SubInk,
                        lineHeight = 17.sp,
                    )
                    TextButton(
                        onClick = { AppLinks.openPrivacyPolicy(context) },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = "개인정보처리방침 열기 ›",
                            color = IngeupColors.Coral,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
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

/**
 * 정보/설정 영역의 "새 1위 알림" 토글(기본 꺼짐).
 * Android 13+ 에서는 토글을 켤 때만 POST_NOTIFICATIONS 권한을 요청하고,
 * 거부되면 토글을 꺼진 상태로 되돌리고 이유를 한 줄로 안내한다.
 */
@Composable
private fun NotificationSettingsSection(
    enabled: Boolean,
    notice: String?,
    onToggle: (Boolean) -> Unit,
    onPermissionDenied: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onToggle(true) else onPermissionDenied()
    }
    InfoSection(title = "알림") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "새 1위 알림",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IngeupColors.Ink,
                )
                Text(
                    text = "6시간마다 확인해 국내·국외 일간 1위가 바뀌면 알려 드려요. (기본 꺼짐)",
                    fontSize = 11.5.sp,
                    color = IngeupColors.SubInk,
                    lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { wantOn ->
                    if (!wantOn) {
                        onToggle(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NewTopNotifier.canPostNotifications(context)
                    ) {
                        // Android 13+ 에서는 알림 권한을 토글을 켤 때만 요청한다.
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onToggle(true)
                    }
                },
                colors = ingeupSwitchColors(),
            )
        }
        if (!notice.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = notice,
                fontSize = 11.5.sp,
                color = IngeupColors.CoralDeep,
                lineHeight = 16.sp,
            )
        }
    }
}

/**
 * 정보/설정 영역의 "관심 카테고리 알림" 섹션(기본 모두 꺼짐).
 * 국내 카테고리 목록에서 복수 선택 토글을 제공하고, 새 1위 알림과 독립적으로 동작한다.
 * Android 13+ 에서는 알림 권한을 처음 켤 때만(토글을 켜는 시점에) 요청하고,
 * 거부되면 꺼진 상태로 되돌리고 이유를 한 줄로 안내한다.
 */
@Composable
private fun InterestCategorySettingsSection(
    categories: List<String>,
    selected: Set<String>,
    notice: String?,
    onToggle: (String, Boolean) -> Unit,
    onPermissionDenied: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val pendingCategory = remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val category = pendingCategory.value
        pendingCategory.value = null
        if (granted) {
            if (category != null) onToggle(category, true)
        } else {
            onPermissionDenied()
        }
    }
    InfoSection(title = "관심 카테고리 알림") {
        Text(
            text = "국내 일간 랭킹에서 선택한 카테고리의 1위가 바뀌면 알려 드려요. 새 1위 알림과 따로 동작하며 기본은 모두 꺼짐입니다. (카테고리당 하루 1건 · 한 번에 최대 3건)",
            fontSize = 11.5.sp,
            color = IngeupColors.SubInk,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.height(6.dp))
        if (categories.isEmpty()) {
            Text(
                text = "표시할 국내 카테고리가 없어요.",
                fontSize = 12.sp,
                color = IngeupColors.SubInk,
            )
        }
        categories.forEach { category ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = category,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = IngeupColors.Ink,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = category in selected,
                    onCheckedChange = { wantOn ->
                        if (!wantOn) {
                            onToggle(category, false)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !NewTopNotifier.canPostNotifications(context)
                        ) {
                            // 알림 권한은 처음 켤 때만(토글을 켜는 시점에) 요청한다.
                            pendingCategory.value = category
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggle(category, true)
                        }
                    },
                    colors = ingeupSwitchColors(),
                )
            }
        }
        if (!notice.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = notice,
                fontSize = 11.5.sp,
                color = IngeupColors.CoralDeep,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun ingeupSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = IngeupColors.Coral,
    uncheckedThumbColor = Color.White,
    uncheckedTrackColor = IngeupColors.Outline,
    uncheckedBorderColor = IngeupColors.Outline,
)

private fun openYouTube(context: Context, item: RankingItem) {
    openExternalUrl(context, youtubeUrlFor(item))
}

/** 외부 브라우저/유튜브 앱으로 URL을 연다(열 수 있는 앱이 없으면 조용히 넘어간다). */
private fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        // 유튜브 앱/브라우저가 없는 환경이면 아무 일도 하지 않는다.
    }
}
