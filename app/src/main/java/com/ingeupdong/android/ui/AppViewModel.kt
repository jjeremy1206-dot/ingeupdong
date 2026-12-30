package com.ingeupdong.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingRepository
import com.ingeupdong.android.data.RankingSearchHit
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region
import com.ingeupdong.android.data.RemoteFeedResult
import com.ingeupdong.android.data.SortOrder
import com.ingeupdong.android.data.VideoType
import com.ingeupdong.android.data.availableCategories
import com.ingeupdong.android.data.pickNewerDocument
import com.ingeupdong.android.data.searchRankings
import com.ingeupdong.android.favorites.FavoriteChannel
import com.ingeupdong.android.favorites.FavoriteTab
import com.ingeupdong.android.favorites.FavoriteVideo
import com.ingeupdong.android.favorites.FavoritesStore
import com.ingeupdong.android.favorites.channelKey
import com.ingeupdong.android.notifications.NewTopCheckWorker
import com.ingeupdong.android.notifications.NewTopStore
import com.ingeupdong.android.notifications.baselineFrom
import com.ingeupdong.android.notifications.InterestCategoryStore
import com.ingeupdong.android.notifications.interestBaselineFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 지금 화면에 보이는 데이터가 어디서 왔는지. */
enum class FeedSource(val label: String) {
    BUNDLED("내장 데이터"),
    CACHED_REMOTE("저장된 원격 피드"),
    REMOTE("원격 피드"),
}

data class RankingUiState(
    val document: RankingsDocument? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val region: Region = Region.DOMESTIC,
    val period: Period = Period.WEEKLY,
    val videoType: VideoType = VideoType.ALL,
    /** 선택한 카테고리. null 이면 전체. */
    val category: String? = null,
    /** 정렬 기준. 기본은 급상승순(시간당 조회수). */
    val sortOrder: SortOrder = SortOrder.RISING,
    val source: FeedSource = FeedSource.BUNDLED,
    val infoVisible: Boolean = false,
    val message: String? = null,
    /** 새 1위 알림 설정 (기본 꺼짐, 기기에 저장). */
    val newTopNotificationEnabled: Boolean = false,
    /** 알림 권한 거부 등으로 켜지 못한 이유 한 줄 안내. */
    val notificationNotice: String? = null,
    /** 관심 카테고리 알림으로 켜 둔 국내 카테고리 (기본 모두 꺼짐, 기기에 저장). */
    val interestCategories: Set<String> = emptySet(),
    /** 관심 카테고리 알림 권한 거부 등 한 줄 안내. */
    val interestNotice: String? = null,
    /** 알림 탭으로 화면을 옮길 때마다 증가 — 목록을 맨 위로 되돌리는 데 쓴다. */
    val navNonce: Int = 0,
    /** 상단 돋보기 버튼으로 연 검색 화면이 열려 있는지. */
    val searchVisible: Boolean = false,
    /** 검색 입력값. 검색할 때 앞뒤 공백을 제거하고 대소문자를 무시한다. */
    val searchQuery: String = "",
    /** 상단 "★ 즐겨찾기" 탭이 열려 있는지. */
    val favoritesVisible: Boolean = false,
    /** 즐겨찾기 화면의 서브 탭: [영상] / [채널]. */
    val favoriteTab: FavoriteTab = FavoriteTab.VIDEOS,
    /** 기기에 저장된 영상 즐겨찾기 스냅샷(최근 저장 순). */
    val favoriteVideos: List<FavoriteVideo> = emptyList(),
    /** 기기에 저장된 채널 즐겨찾기(최근 저장 순). */
    val favoriteChannels: List<FavoriteChannel> = emptyList(),
)

/** 검색 화면을 연다(입력하던 검색어는 유지). */
fun RankingUiState.openedSearch(): RankingUiState = copy(searchVisible = true)

/** 검색 화면을 닫고 검색어를 비운다. */
fun RankingUiState.closedSearch(): RankingUiState = copy(searchVisible = false, searchQuery = "")

/** 검색어를 바꾼다. */
fun RankingUiState.withSearchQuery(query: String): RankingUiState = copy(searchQuery = query)

/** 검색 화면이 열려 있고 공백이 아닌 검색어가 있는지. */
fun RankingUiState.isSearching(): Boolean = searchVisible && searchQuery.trim().isNotEmpty()

/**
 * 현재 문서 전체(국내/국외 · 주간/월간/일간 · 일반/쇼츠)에서 영상 제목·채널명으로 검색한 결과.
 * videoId 중복은 [searchRankings] 가 정리한다.
 */
fun RankingUiState.searchResults(): List<RankingSearchHit> = searchRankings(document, searchQuery)

class RankingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RankingRepository(application)
    private val newTopStore = NewTopStore(application)
    private val interestStore = InterestCategoryStore(application)
    private val favoritesStore = FavoritesStore(application)
    private val _state = MutableStateFlow(
        RankingUiState(
            newTopNotificationEnabled = newTopStore.enabled,
            interestCategories = interestStore.selectedCategories.toSet(),
            favoriteVideos = favoritesStore.loadVideos(),
            favoriteChannels = favoritesStore.loadChannels(),
        ),
    )
    val state: StateFlow<RankingUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val (bundled, cached) = withContext(Dispatchers.IO) {
                repository.loadBundled() to repository.loadCachedRemote()
            }
            val chosen = pickNewerDocument(bundled, cached)
            val source = when {
                chosen == null -> FeedSource.BUNDLED
                cached != null && chosen === cached -> FeedSource.CACHED_REMOTE
                else -> FeedSource.BUNDLED
            }
            _state.update {
                it.copy(document = chosen, source = source, loading = false)
            }
            // 첫 실행 직후 원격 피드를 조용히 확인한다.
            // 404(아직 미배포)이거나 네트워크가 없으면 내장/저장 데이터를 그대로 보여 준다.
            refreshRemote(manual = false)
        }
    }

    fun selectRegion(region: Region) = _state.update {
        it.copy(
            region = region,
            favoritesVisible = false,
            category = validCategory(it.document, region, it.period, it.videoType, it.category),
        )
    }

    fun selectPeriod(period: Period) = _state.update {
        it.copy(period = period, category = validCategory(it.document, it.region, period, it.videoType, it.category))
    }

    fun selectVideoType(type: VideoType) = _state.update {
        it.copy(videoType = type, category = validCategory(it.document, it.region, it.period, type, it.category))
    }

    /** 카테고리 선택. null 이면 전체. 이미 선택된 카테고리를 다시 누르면 전체로 돌아간다. */
    fun selectCategory(category: String?) = _state.update {
        it.copy(category = if (category != null && category == it.category) null else category)
    }

    fun selectSortOrder(sortOrder: SortOrder) = _state.update { it.copy(sortOrder = sortOrder) }
    fun openInfo() = _state.update { it.copy(infoVisible = true) }
    fun closeInfo() = _state.update {
        it.copy(infoVisible = false, notificationNotice = null, interestNotice = null)
    }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    /** 상단 돋보기 버튼: 검색 화면을 연다(즐겨찾기 화면은 닫는다). */
    fun openSearch() = _state.update { it.openedSearch().copy(favoritesVisible = false) }

    /** 검색 화면 닫기: 화면을 닫고 검색어를 비운다. */
    fun closeSearch() = _state.update { it.closedSearch() }

    /** 검색 입력창의 글자 변경. */
    fun setSearchQuery(query: String) = _state.update { it.withSearchQuery(query) }

    /** 상단 "★ 즐겨찾기" 진입: 즐겨찾기 화면을 연다(검색은 닫는다). */
    fun openFavorites() = _state.update {
        it.copy(favoritesVisible = true, searchVisible = false, searchQuery = "")
    }

    /** 즐겨찾기 화면 닫기(기기 뒤로 가기·국내/국외 탭): 랭킹 화면으로 돌아간다. */
    fun closeFavorites() = _state.update { it.copy(favoritesVisible = false) }

    /** 즐겨찾기 화면의 [영상] / [채널] 서브 탭 전환. */
    fun selectFavoriteTab(tab: FavoriteTab) = _state.update { it.copy(favoriteTab = tab) }

    /**
     * 영상 즐겨찾기 토글(기기 저장). 별표를 누르면 즉시 저장/해제되고,
     * 저장할 때는 지금 카드의 스냅샷(제목·채널·썸네일·주소·쇼츠 여부·조회수 등)을 통째로 남겨
     * 랭킹에서 사라져도 다시 볼 수 있게 한다.
     */
    fun toggleVideoFavorite(item: RankingItem) {
        if (item.videoId.isBlank()) return
        val wasFavorite = _state.value.favoriteVideos.any { it.videoId == item.videoId }
        val updated = favoritesStore.toggleVideo(item)
        _state.update {
            it.copy(
                favoriteVideos = updated,
                message = if (wasFavorite) {
                    "영상 즐겨찾기에서 해제했어요."
                } else {
                    "영상 즐겨찾기에 저장했어요. ★ 즐겨찾기에서 다시 볼 수 있어요."
                },
            )
        }
    }

    /** 채널 즐겨찾기 토글(기기 저장). 채널 ID 가 있으면 ID 로, 없으면 채널명으로 구분한다. */
    fun toggleChannelFavorite(channelId: String, channelName: String, category: String = "") {
        val key = channelKey(channelId, channelName)
        if (key.isEmpty()) return
        val wasFavorite = _state.value.favoriteChannels.any { it.key == key }
        val updated = favoritesStore.toggleChannel(channelId, channelName, category)
        _state.update {
            it.copy(
                favoriteChannels = updated,
                message = if (wasFavorite) {
                    "채널 즐겨찾기에서 해제했어요."
                } else {
                    "채널을 즐겨찾기에 저장했어요. ★ 즐겨찾기 > 채널에서 급상승 영상을 모아 볼 수 있어요."
                },
            )
        }
    }

    /**
     * 새 1위 알림 토글.
     * 켤 때는 현재 문서로 기준(updatedAt·국내/국외 일간 1위 videoId)만 조용히 저장하고(알림 없음)
     * 6시간 주기 WorkManager 작업을 등록한다. 끕니다. 관심 카테고리 알림이 켜져 있으면 작업은 유지한다.
     */
    fun setNewTopNotificationEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        newTopStore.enabled = enabled
        if (enabled) {
            val document = _state.value.document
            if (document != null) {
                newTopStore.saveBaseline(baselineFrom(document))
            } else {
                newTopStore.clearBaseline()
            }
            NewTopCheckWorker.schedule(app)
            _state.update {
                it.copy(newTopNotificationEnabled = true, notificationNotice = null)
            }
        } else {
            newTopStore.clearBaseline()
            // 관심 카테고리 알림이 남아 있으면 같은 주기 작업을 계속 써야 한다.
            if (interestStore.selectedCategories.isEmpty()) NewTopCheckWorker.cancel(app)
            _state.update {
                it.copy(newTopNotificationEnabled = false, notificationNotice = null)
            }
        }
    }

    /**
     * 관심 카테고리 알림 토글(국내 카테고리 복수 선택, 기본 모두 꺼짐).
     * 새 1위 알림과 독립 동작하며, 켤 때는 현재 문서로 기준만 저장하고 알림을 보내지 않는다.
     * 선택이 하나라도 있거나 새 1위 알림이 켜져 있으면 같은 6시간 WorkManager 작업을 유지한다.
     */
    fun setInterestCategoryEnabled(category: String, enabled: Boolean) {
        val app = getApplication<Application>()
        val target = category.trim()
        if (target.isEmpty()) return
        val current = interestStore.selectedCategories
        val updated = if (enabled) {
            if (target in current) current else current + target
        } else {
            current.filterNot { it == target }
        }
        interestStore.selectedCategories = updated
        if (updated.isEmpty()) {
            interestStore.clearState()
        } else if (enabled) {
            val document = _state.value.document
            if (document != null) {
                // 기준은 지금 문서로 맞추되, 기존 카테고리의 스팸 방지(마지막 알림 시각)는 유지한다.
                val previous = interestStore.loadState()
                val baseline = interestBaselineFrom(document, updated)
                val merged = if (previous != null) {
                    baseline.copy(lastNotifiedAtMillis = previous.lastNotifiedAtMillis.filterKeys { it in updated })
                } else {
                    baseline
                }
                interestStore.saveState(merged)
            } else {
                interestStore.clearState()
            }
        }
        if (updated.isNotEmpty() || newTopStore.enabled) {
            NewTopCheckWorker.schedule(app)
        } else {
            NewTopCheckWorker.cancel(app)
        }
        _state.update {
            it.copy(interestCategories = updated.toSet(), interestNotice = null)
        }
    }

    /** Android 13+ 알림 권한을 거부했을 때: 토글을 꺼진 상태로 되돌리고 이유를 한 줄 안내한다. */
    fun onNotificationPermissionDenied() {
        newTopStore.enabled = false
        _state.update {
            it.copy(
                newTopNotificationEnabled = false,
                notificationNotice = "알림 권한이 거부되어 새 1위 알림을 켤 수 없어요. 기기 설정에서 알림을 허용해 주세요.",
            )
        }
    }

    /** 관심 카테고리 알림을 켜려는데 알림 권한이 거부된 경우: 꺼진 상태 유지 + 한 줄 안내. */
    fun onInterestNotificationPermissionDenied() {
        _state.update {
            it.copy(
                interestNotice = "알림 권한이 거부되어 관심 카테고리 알림을 켤 수 없어요. 기기 설정에서 알림을 허용해 주세요.",
            )
        }
    }

    /**
     * 알림을 탭해 들어왔을 때 해당 화면으로 이동한다.
     * 새 1위 알림이면 국내/국외 · 일간, 관심 카테고리 알림이면 국내 일간 + 해당 카테고리 필터가 걸린다.
     */
    fun applyNotificationTarget(region: Region, period: Period, category: String? = null) {
        val targetCategory = category?.trim()?.takeIf { it.isNotEmpty() }
        _state.update {
            it.copy(
                region = region,
                period = period,
                videoType = VideoType.ALL,
                category = targetCategory,
                sortOrder = SortOrder.RISING,
                favoritesVisible = false,
                notificationNotice = null,
                interestNotice = null,
                navNonce = it.navNonce + 1,
            )
        }
        // 알림이 알린 최신 원격 피드를 화면에도 반영한다(실패하면 기존 데이터 유지).
        refreshRemote(manual = false)
    }

    fun refresh() = refreshRemote(manual = true)

    /** 새 선택(지역·기간·영상 구분)에 해당 카테고리가 없으면 전체(null)로 되돌린다. */
    private fun validCategory(
        document: RankingsDocument?,
        region: Region,
        period: Period,
        type: VideoType,
        category: String?,
    ): String? = category?.takeIf { availableCategories(document, region, period, type).contains(it) }

    private fun refreshRemote(manual: Boolean) {
        if (_state.value.refreshing) return
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            val url = _state.value.document?.remoteFeedUrl?.takeIf { it.isNotBlank() }
                ?: com.ingeupdong.android.data.DEFAULT_REMOTE_FEED_URL
            val result = withContext(Dispatchers.IO) { repository.fetchRemote(url) }
            when (result) {
                is RemoteFeedResult.Success -> {
                    withContext(Dispatchers.IO) { repository.saveCachedRemote(result.document) }
                    _state.update {
                        it.copy(
                            document = result.document,
                            source = FeedSource.REMOTE,
                            refreshing = false,
                            loading = false,
                            category = validCategory(
                                result.document, it.region, it.period, it.videoType, it.category,
                            ),
                            message = if (manual) "최신 데이터로 새로고침했습니다." else it.message,
                        )
                    }
                }
                RemoteFeedResult.NotFound -> _state.update {
                    it.copy(
                        refreshing = false,
                        loading = false,
                        message = if (manual) "아직 원격 피드가 없어 내장 데이터를 표시합니다." else it.message,
                    )
                }
                RemoteFeedResult.Failed -> _state.update {
                    it.copy(
                        refreshing = false,
                        loading = false,
                        message = if (manual) "원격 피드를 불러오지 못해 저장된 데이터를 표시합니다." else it.message,
                    )
                }
            }
        }
    }
}
