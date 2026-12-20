package com.ingeupdong.android.data

import kotlinx.serialization.json.Json

/** rankings.json 파싱용 설정: 서버가 필드를 더해도 앱이 깨지지 않도록 관대하게 읽는다. */
val rankingJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    encodeDefaults = false
}

/** JSON 문자열을 RankingsDocument 로 파싱한다. 형식이 맞지 않으면 null. */
fun parseRankings(jsonText: String): RankingsDocument? {
    if (jsonText.isBlank()) return null
    val doc = try {
        rankingJson.decodeFromString(RankingsDocument.serializer(), jsonText)
    } catch (e: Exception) {
        return null
    }
    return doc.takeIf { isUsableRankings(it) }
}

/** 앱 화면을 채우기에 충분한 문서인지 확인한다 (스키마 버전 1, 국내/국외 + 기간별 항목). */
fun isUsableRankings(doc: RankingsDocument?): Boolean {
    if (doc == null) return false
    if (doc.schemaVersion != 1) return false
    val domestic = doc.regions["domestic"] ?: return false
    val global = doc.regions["global"] ?: return false
    return listOf(domestic, global).all { region ->
        region.periods.values.any { it.items.isNotEmpty() }
    }
}

/** 두 문서 중 updatedAt 이 더 최신인 쪽을 고른다 (ISO-8601 UTC 문자열 비교). */
fun pickNewerDocument(bundled: RankingsDocument?, remote: RankingsDocument?): RankingsDocument? {
    if (bundled == null) return remote
    if (remote == null) return bundled
    return if (remote.updatedAt >= bundled.updatedAt) remote else bundled
}
