package com.ingeupdong.android.notifications

import android.content.Context

/** 새 1위 알림 설정(기본 꺼짐)과 마지막 확인 기준(updatedAt·국내/국외 일간 1위 videoId)을 저장한다. */
class NewTopStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLED, value).commit()
        }

    fun loadBaseline(): TopBaseline? {
        if (!prefs.contains(KEY_UPDATED_AT)) return null
        val updatedAt = prefs.getString(KEY_UPDATED_AT, null) ?: return null
        if (updatedAt.isBlank()) return null
        return TopBaseline(
            updatedAt = updatedAt,
            domesticDailyTopId = prefs.getString(KEY_DOMESTIC_TOP_ID, null),
            globalDailyTopId = prefs.getString(KEY_GLOBAL_TOP_ID, null),
        )
    }

    fun saveBaseline(baseline: TopBaseline) {
        prefs.edit()
            .putString(KEY_UPDATED_AT, baseline.updatedAt)
            .putString(KEY_DOMESTIC_TOP_ID, baseline.domesticDailyTopId)
            .putString(KEY_GLOBAL_TOP_ID, baseline.globalDailyTopId)
            .commit()
    }

    fun clearBaseline() {
        prefs.edit()
            .remove(KEY_UPDATED_AT)
            .remove(KEY_DOMESTIC_TOP_ID)
            .remove(KEY_GLOBAL_TOP_ID)
            .commit()
    }

    companion object {
        const val PREFS_NAME = "ingeupdong_new_top_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_UPDATED_AT = "baseline_updated_at"
        private const val KEY_DOMESTIC_TOP_ID = "baseline_domestic_top_id"
        private const val KEY_GLOBAL_TOP_ID = "baseline_global_top_id"
    }
}
