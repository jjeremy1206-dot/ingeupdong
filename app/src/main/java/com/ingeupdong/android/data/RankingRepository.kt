package com.ingeupdong.android.data

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** 원격 피드 조회 결과. 404 는 "아직 원격 피드가 없음"으로 구분해 조용히 내장 데이터를 쓴다. */
sealed class RemoteFeedResult {
    data class Success(val document: RankingsDocument) : RemoteFeedResult()
    object NotFound : RemoteFeedResult()
    object Failed : RemoteFeedResult()
}

class RankingRepository(private val context: Context) {

    private val remoteCacheFile: File
        get() = File(context.filesDir, "rankings_remote_cache.json")

    /** 앱에 번들된 assets/rankings.json — 첫 실행 즉시 표시용. */
    fun loadBundled(): RankingsDocument? = try {
        context.assets.open(BUNDLED_ASSET_NAME).bufferedReader(Charsets.UTF_8).use { reader ->
            parseRankings(reader.readText())
        }
    } catch (e: Exception) {
        null
    }

    /** 지난번 원격 새로고침에 성공했던 문서 (오프라인에서도 최신본 유지). */
    fun loadCachedRemote(): RankingsDocument? = try {
        if (remoteCacheFile.exists()) parseRankings(remoteCacheFile.readText(Charsets.UTF_8)) else null
    } catch (e: Exception) {
        null
    }

    fun saveCachedRemote(document: RankingsDocument) {
        try {
            remoteCacheFile.writeText(rankingJson.encodeToString(RankingsDocument.serializer(), document), Charsets.UTF_8)
        } catch (e: Exception) {
            // 캐시 저장 실패는 무시 (다음에 다시 시도)
        }
    }

    /**
     * 원격 rankings.json 을 가져온다.
     * - 404: RemoteFeedResult.NotFound (아직 GitHub Pages 미배포 등 → 내장 데이터 유지)
     * - 그 외 오류/파싱 실패: RemoteFeedResult.Failed
     */
    fun fetchRemote(
        url: String = DEFAULT_REMOTE_FEED_URL,
        connectTimeoutMs: Int = 5_000,
        readTimeoutMs: Int = 8_000,
    ): RemoteFeedResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = connection.responseCode
            when {
                code == HttpURLConnection.HTTP_NOT_FOUND -> RemoteFeedResult.NotFound
                code !in 200..299 -> RemoteFeedResult.Failed
                else -> {
                    val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val doc = parseRankings(text)
                    if (doc != null) RemoteFeedResult.Success(doc) else RemoteFeedResult.Failed
                }
            }
        } catch (e: Exception) {
            RemoteFeedResult.Failed
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }
}
