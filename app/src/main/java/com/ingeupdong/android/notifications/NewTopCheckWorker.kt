package com.ingeupdong.android.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ingeupdong.android.data.DEFAULT_REMOTE_FEED_URL
import com.ingeupdong.android.data.RankingRepository
import com.ingeupdong.android.data.RemoteFeedResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * 6시간마다(네트워크 연결 시) 원격 rankings.json 을 받아 아래 로컬 알림을 확인하는 WorkManager 주기 작업.
 * (서버·FCM·exact alarm 없음, v0.5.0 에서 관심 카테고리 알림을 같은 작업에 얹음)
 * - 새 1위 알림: 국내·국외 일간 1위 videoId 변화
 * - 관심 카테고리 알림: 선택한 국내 카테고리별 일간 1위 videoId 변화 (카테고리당 하루 1건·전체 최대 3건)
 */
class NewTopCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val store = NewTopStore(applicationContext)
        val interestStore = InterestCategoryStore(applicationContext)
        val newTopEnabled = store.enabled
        val interestCategories = interestStore.selectedCategories
        // 새 1위 알림과 관심 카테고리 알림이 모두 꺼져 있으면 아무것도 하지 않는다.
        if (!newTopEnabled && interestCategories.isEmpty()) return@withContext Result.success()

        val repository = RankingRepository(applicationContext)
        when (val result = repository.fetchRemote(DEFAULT_REMOTE_FEED_URL)) {
            is RemoteFeedResult.Success -> {
                val document = result.document
                var handled = false

                if (newTopEnabled) {
                    val check = checkForNewTop(store.loadBaseline(), document)
                    // updatedAt 이 저장된 값과 같으면 아무것도 하지 않고 건너뛴다.
                    if (!check.skipped) {
                        store.saveBaseline(check.baseline)
                        handled = true
                        check.changes.forEach { change -> NewTopNotifier.show(applicationContext, change) }
                    }
                }

                if (interestCategories.isNotEmpty()) {
                    val check = checkInterestCategories(
                        selectedCategories = interestCategories,
                        previous = interestStore.loadState(),
                        document = document,
                        nowMillis = System.currentTimeMillis(),
                    )
                    if (!check.skipped) {
                        interestStore.saveState(check.state)
                        handled = true
                        check.changes.forEach { change -> InterestCategoryNotifier.show(applicationContext, change) }
                    }
                }

                // 알림을 탭했을 때 최신 문서가 바로 보이도록 앱 캐시도 갱신해 둔다.
                if (handled) repository.saveCachedRemote(document)
                Result.success()
            }
            // 원격 피드가 없거나 일시적으로 받지 못하면 다음 주기(6시간 뒤)에 다시 시도한다.
            RemoteFeedResult.NotFound, RemoteFeedResult.Failed -> Result.success()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "ingeupdong_new_top_check"
        const val INTERVAL_HOURS = 6L

        /** 주기 작업 등록: 6시간 간격, NetworkType.CONNECTED 조건, exact alarm 미사용. */
        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<NewTopCheckWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
