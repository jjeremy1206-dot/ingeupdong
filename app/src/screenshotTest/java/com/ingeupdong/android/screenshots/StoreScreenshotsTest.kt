package com.ingeupdong.android.screenshots

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.ingeupdong.android.data.RankingItem
import com.ingeupdong.android.data.RankingsDocument
import com.ingeupdong.android.data.Region
import com.ingeupdong.android.data.Period
import com.ingeupdong.android.data.SortOrder
import com.ingeupdong.android.data.VideoType
import com.ingeupdong.android.data.parseRankings
import com.ingeupdong.android.data.searchRankings
import com.ingeupdong.android.data.selectRankings
import com.ingeupdong.android.ui.FeedSource
import com.ingeupdong.android.ui.InguepDongScreen
import com.ingeupdong.android.ui.RankingUiState
import com.ingeupdong.android.ui.theme.IngeupDongTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Play 스토어 등록용 폰 스크린샷 7장.
 *
 * - 실제 앱 화면(InguepDongScreen, InguepDongApp 과 같은 컴포저블)을 JVM 에서 그대로 렌더한다.
 *   (에뮬레이터·실기기 없이 Robolectric 네이티브 그래픽 + Roborazzi 로 캡처)
 * - 화면 설정: 432dp × 768dp, 400dpi → 1080 × 1920 px (9:16)
 * - `showAd = false`: 하단 AdMob 배너 영역을 아예 그리지 않아 테스트 광고가 찍히지 않는다.
 * - 썸네일은 실제 수집 데이터의 thumbnailUrl 을 Coil 로 미리 받아 메모리 캐시에 올린 뒤 렌더한다.
 *
 * 실행: ./gradlew --no-daemon testDebugUnitTest --tests "com.ingeupdong.android.screenshots.StoreScreenshotsTest" -PscreenshotTests
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w432dp-h768dp-400dpi")
class StoreScreenshotsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val document: RankingsDocument by lazy {
        val candidates = listOf(File("src/main/assets/rankings.json"), File("app/src/main/assets/rankings.json"))
        parseRankings(candidates.first { it.exists() }.readText(Charsets.UTF_8))
            ?: error("rankings.json 파싱 실패")
    }

    private fun outputFile(name: String): File {
        val dir = listOf(File("store/screenshots"), File("../store/screenshots"), File("../../store/screenshots"))
            .first { it.parentFile?.exists() == true }
        dir.mkdirs()
        return File(dir, name)
    }

    private fun baseState() = RankingUiState(
        document = document,
        loading = false,
        refreshing = false,
        source = FeedSource.BUNDLED,
    )

    /**
     * 보일 카드들의 썸네일(128dp×72dp = 320×180px)을 Coil 메모리 캐시에 미리 받아 둔다.
     * Robolectric 메인 스레드에서 runBlocking 으로 기다리면 메인 루퍼가 멈춰 교착되므로
     * 별도 스레드에서 실행하며 메인 루퍼를 계속 깨워 준다.
     */
    private fun preloadThumbnails(items: List<RankingItem>, count: Int = 12) {
        val loader: ImageLoader = context.imageLoader
        val targets = items.filter { it.thumbnailUrl.isNotBlank() }.take(count)
        val t = Thread {
            runBlocking {
                targets.forEach { item ->
                    try {
                        val request = ImageRequest.Builder(context)
                            .data(item.thumbnailUrl)
                            .size(320, 180)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .build()
                        val result = loader.execute(request)
                        println("THUMB ${item.videoId} -> ${result is coil.request.SuccessResult}")
                    } catch (e: Throwable) {
                        println("THUMB ${item.videoId} ERROR ${e.javaClass.name}: ${e.message}")
                    }
                }
            }
        }
        t.start()
        val end = System.currentTimeMillis() + 40_000
        while (t.isAlive && System.currentTimeMillis() < end) {
            Thread.sleep(100)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
        }
        if (t.isAlive) {
            println("PRELOAD TIMEOUT")
            t.interrupt()
        }
    }

    private fun setUpCoil() {
        // Robolectric 소프트웨어 캔버스에서도 그려지도록 하드웨어 비트맵을 끈다.
        Coil.setImageLoader(
            ImageLoader.Builder(context)
                .allowHardware(false)
                .build(),
        )
    }

    private fun capture(name: String) {
        val file = outputFile(name)
        composeRule.waitForIdle()
        val deadline = System.currentTimeMillis() + 3_000
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(250)
            composeRule.waitForIdle()
        }
        captureScreenRoboImage(file.absolutePath)
        val bmp = BitmapFactory.decodeFile(file.absolutePath)
        println("CAPTURED $name ${bmp?.width}x${bmp?.height} ${file.length()} bytes")
    }

    private val verticalLazyList =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    @Test
    fun capture01_domesticDailyTop() {
        setUpCoil()
        val state = baseState().copy(region = Region.DOMESTIC, period = Period.DAILY, videoType = VideoType.ALL)
        val items = selectRankings(document, Region.DOMESTIC, Period.DAILY, VideoType.ALL)
        preloadThumbnails(items)
        composeRule.setContent { IngeupDongTheme { InguepDongScreen(state = state, showAd = false) } }
        // 스크롤하지 않은 맨 위 상태: 상단 국내|국외 · 기간/형식/카테고리 필터 · 정렬 · 1위부터 보여 준다.
        capture("01-domestic-daily.png")
    }

    @Test
    fun capture02_globalDaily() {
        setUpCoil()
        val state = baseState().copy(region = Region.GLOBAL, period = Period.DAILY, videoType = VideoType.ALL)
        val items = selectRankings(document, Region.GLOBAL, Period.DAILY, VideoType.ALL)
        preloadThumbnails(items)
        composeRule.setContent { IngeupDongTheme { InguepDongScreen(state = state, showAd = false) } }
        capture("02-global-daily.png")
    }

    @Test
    fun capture03_shortsFilter() {
        setUpCoil()
        val state = baseState().copy(region = Region.DOMESTIC, period = Period.DAILY, videoType = VideoType.SHORTS)
        val items = selectRankings(document, Region.DOMESTIC, Period.DAILY, VideoType.SHORTS, sortOrder = SortOrder.RISING)
        preloadThumbnails(items)
        composeRule.setContent { IngeupDongTheme { InguepDongScreen(state = state, showAd = false) } }
        capture("03-shorts-filter.png")
    }

    @Test
    fun capture04_categoryFilter() {
        setUpCoil()
        val state = baseState().copy(
            region = Region.DOMESTIC,
            period = Period.DAILY,
            videoType = VideoType.ALL,
            category = "게임",
        )
        val items = selectRankings(document, Region.DOMESTIC, Period.DAILY, VideoType.ALL, category = "게임")
        preloadThumbnails(items)
        composeRule.setContent { IngeupDongTheme { InguepDongScreen(state = state, showAd = false) } }
        capture("04-category-filter.png")
    }

    @Test
    fun capture05_interestCategoryNotification() {
        setUpCoil()
        val state = baseState().copy(
            infoVisible = true,
            interestCategories = setOf("게임", "여행", "음악"),
        )
        composeRule.setContent { IngeupDongTheme { InguepDongScreen(state = state, showAd = false) } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("관심 카테고리 알림").performScrollTo()
        composeRule.waitForIdle()
        // 섹션 제목만 보이는 위치에서 한 화면 더 올려 카테고리 토글 목록이 보이게 한다.
        val scrollables = composeRule.onAllNodes(verticalLazyList).fetchSemanticsNodes().size
        println("VERTICAL SCROLLABLES: $scrollables")
        composeRule.onAllNodes(verticalLazyList)[scrollables - 1].performTouchInput {
            swipe(
                start = Offset(centerX, top + height * 0.78f),
                end = Offset(centerX, top + height * 0.36f),
                durationMillis = 600,
            )
        }
        composeRule.waitForIdle()
        capture("05-interest-category-notify.png")
    }

    @Test
    fun capture06_infoDialog() {
        setUpCoil()
        val state = baseState().copy(infoVisible = true)
        composeRule.setContent { IngeupDongTheme { InguepDongScreen(state = state, showAd = false) } }
        capture("06-info-dialog.png")
    }

    @Test
    fun capture07_searchResults() {
        setUpCoil()
        // "라면" 검색: 첫 카드가 국내 주간·월간·일간 2위(목록·순위 뱃지)로 잡히는지 확인한다.
        val query = "라면"
        val hits = searchRankings(document, query)
        check(hits.isNotEmpty()) { "검색 결과가 비어 있음: $query" }
        println("SEARCH $query -> ${hits.size} hits, first badges=${hits.first().badgeLabels}")
        val state = baseState().copy(searchVisible = true, searchQuery = query)
        preloadThumbnails(hits.map { it.item })
        composeRule.setContent { IngeupDongTheme { InguepDongScreen(state = state, showAd = false) } }
        capture("07-search.png")
    }
}
