package com.ingeupdong.android.notifications

import android.content.Context
import com.ingeupdong.android.data.RankingsDocument
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * 관심 카테고리 알림 설정(기본 모두 꺼짐)과 마지막 확인 기준
 * (updatedAt · 카테고리별 국내 일간 1위 videoId · 카테고리별 마지막 알림 시각)을 저장한다.
 * 새 1위 알림(NewTopStore)과는 독립된 저장소다.
 */
class InterestCategoryStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(String.serializer())
    private val stringMapSerializer = MapSerializer(String.serializer(), String.serializer())
    private val longMapSerializer = MapSerializer(String.serializer(), Long.serializer())

    /** 켜 둔 관심 카테고리 목록 (선택 순서 유지, 기본 빈 목록 = 모두 꺼짐). */
    var selectedCategories: List<String>
        get() = decodeList(prefs.getString(KEY_SELECTED, null))
        set(value) {
            val cleaned = value.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            prefs.edit().putString(KEY_SELECTED, json.encodeToString(listSerializer, cleaned)).commit()
        }

    fun loadState(): InterestCategoryState? {
        val updatedAt = prefs.getString(KEY_UPDATED_AT, null) ?: return null
        if (updatedAt.isBlank()) return null
        return InterestCategoryState(
            updatedAt = updatedAt,
            topIds = decodeStringMap(prefs.getString(KEY_TOP_IDS, null)),
            lastNotifiedAtMillis = decodeLongMap(prefs.getString(KEY_NOTIFIED_AT, null)),
        )
    }

    fun saveState(state: InterestCategoryState) {
        prefs.edit()
            .putString(KEY_UPDATED_AT, state.updatedAt)
            .putString(KEY_TOP_IDS, json.encodeToString(stringMapSerializer, state.topIds))
            .putString(KEY_NOTIFIED_AT, json.encodeToString(longMapSerializer, state.lastNotifiedAtMillis))
            .commit()
    }

    /** 현재 문서로 선택한 카테고리들의 기준만 저장한다(알림 시각 초기화, 알림 없음). */
    fun saveBaseline(document: RankingsDocument, categories: Collection<String>) {
        saveState(interestBaselineFrom(document, categories))
    }

    fun clearState() {
        prefs.edit()
            .remove(KEY_UPDATED_AT)
            .remove(KEY_TOP_IDS)
            .remove(KEY_NOTIFIED_AT)
            .commit()
    }

    private fun decodeList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(listSerializer, raw).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString(stringMapSerializer, raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun decodeLongMap(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString(longMapSerializer, raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    companion object {
        const val PREFS_NAME = "ingeupdong_interest_category_prefs"
        private const val KEY_SELECTED = "selected_categories"
        private const val KEY_UPDATED_AT = "baseline_updated_at"
        private const val KEY_TOP_IDS = "baseline_top_ids"
        private const val KEY_NOTIFIED_AT = "last_notified_at"
    }
}
