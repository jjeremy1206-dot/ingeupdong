package com.ingeupdong.android.data

import kotlinx.serialization.Serializable

/** 원격 피드 기본 주소 (GitHub Pages). 아직 배포 전이면 404 → 조용히 내장 데이터 사용. */
const val DEFAULT_REMOTE_FEED_URL = "https://jjeremy1206-dot.github.io/ingeupdong/rankings.json"

/** 앱에 번들된 랭킹 데이터 (assets/rankings.json) */
const val BUNDLED_ASSET_NAME = "rankings.json"

@Serializable
data class RankingsDocument(
    val schemaVersion: Int = 1,
    val app: String = "인급동",
    val updatedAt: String = "",
    val timezone: String = "Asia/Seoul",
    val source: String = "",
    val sourceUrl: String = "",
    val remoteFeedUrl: String = DEFAULT_REMOTE_FEED_URL,
    val basisNote: String = "",
    val regions: Map<String, RegionData> = emptyMap(),
)

@Serializable
data class RegionData(
    val label: String = "",
    val channels: List<ChannelInfo> = emptyList(),
    val periods: Map<String, PeriodData> = emptyMap(),
)

@Serializable
data class ChannelInfo(
    val channelId: String = "",
    val name: String = "",
    val category: String = "",
)

@Serializable
data class PeriodData(
    val label: String = "",
    val windowHours: Int = 0,
    val items: List<RankingItem> = emptyList(),
)

@Serializable
data class RankingItem(
    val rank: Int = 0,
    /** 직전 수집본의 같은 지역·기간·형식 목록 순위 (없으면 null). */
    val previousRank: Int? = null,
    /** previousRank - rank. 상승이면 양수, 하락이면 음수, 신규 진입·비교 불가면 null. */
    val rankDelta: Int? = null,
    /** 직전 수집본의 같은 형식 목록에 없던 신규 진입이면 true. (예전 데이터 기본 false) */
    val isNewEntry: Boolean = false,
    val videoId: String,
    val title: String,
    val channelId: String = "",
    val channelName: String = "",
    val category: String = "",
    /** 카테고리 출처: "rule"(영상 단위 보정 규칙 적용) | "channel"(채널 카테고리 유지). */
    val categorySource: String = "channel",
    val views: Long = 0L,
    /**
     * 시간당 조회수 증가 속도(급상승 지표), 소수 첫째 자리.
     * - viewsPerHourSource == "delta": 직전 수집본 대비 실제 증가량 (views - prevViews) / deltaHours
     * - viewsPerHourSource == "avg": views / max(업로드 후 경과시간 + 2, 2) (신규 영상·초기 실행 폴백)
     */
    val viewsPerHour: Double = 0.0,
    /** viewsPerHour 계산 근거: "delta"(직전 수집본 대비 증가량) | "avg"(평균 속도). */
    val viewsPerHourSource: String = "avg",
    /** 직전 수집본 대비 증가한 조회수 (delta 가 아니면 null). */
    val deltaViews: Long? = null,
    /** 직전 수집본과의 경과 시간(시간) (delta 가 아니면 null). */
    val deltaHours: Double? = null,
    /** delta 기반 시간당 증가량 = round(deltaViews / deltaHours, 1) (delta 가 아니면 null). */
    val deltaViewsPerHour: Double? = null,
    val viewsApprox: Boolean = false,
    val publishedAt: String = "",
    val durationSeconds: Int? = null,
    val durationText: String? = null,
    val isShort: Boolean = false,
    val thumbnailUrl: String = "",
    val url: String = "",
)
