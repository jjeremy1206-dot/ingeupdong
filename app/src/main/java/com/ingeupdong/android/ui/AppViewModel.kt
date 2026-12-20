package com.ingeupdong.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.RankingRepository
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region
import com.ingeupdong.android.data.RemoteFeedResult
import com.ingeupdong.android.data.SortOrder
import com.ingeupdong.android.data.VideoType
import com.ingeupdong.android.data.availableCategories
import com.ingeupdong.android.data.pickNewerDocument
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
)

class RankingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RankingRepository(application)
    private val _state = MutableStateFlow(RankingUiState())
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
        it.copy(region = region, category = validCategory(it.document, region, it.period, it.videoType, it.category))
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
    fun closeInfo() = _state.update { it.copy(infoVisible = false) }
    fun consumeMessage() = _state.update { it.copy(message = null) }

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
