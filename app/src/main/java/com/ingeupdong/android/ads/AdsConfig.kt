package com.ingeupdong.android.ads

import com.ingeupdong.android.BuildConfig

/**
 * Google AdMob 배너 광고 설정.
 *
 * 실제 ID는 `local.properties`(권장) 또는 `gradle.properties` 의
 * `ADMOB_APP_ID` · `ADMOB_BANNER_ID` 로 넣으면 빌드 시 [BuildConfig] 에 반영된다.
 * 아무것도 넣지 않으면 Google 공식 테스트 ID가 들어가 테스트 광고만 표시된다.
 */
object AdsConfig {

    /** Google AdMob 공식 테스트 앱 ID */
    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"

    /** Google AdMob 공식 테스트 배너 광고 단위 ID */
    const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"

    /** 빌드에 주입된 AdMob 앱 ID (`AndroidManifest` 의 APPLICATION_ID 메타데이터와 같은 값) */
    val appId: String get() = BuildConfig.ADMOB_APP_ID

    /** 빌드에 주입된 하단 배너 광고 단위 ID */
    val bannerUnitId: String get() = BuildConfig.ADMOB_BANNER_ID

    /** 지금 테스트 ID로 빌드되었는지 (테스트 광고만 표시됨) */
    val isTestMode: Boolean get() = isTestId(appId, bannerUnitId)

    /** 배너를 표시할 수 있는지 (광고 단위 ID가 비어 있지 않은지) */
    val bannerEnabled: Boolean get() = bannerUnitId.isNotBlank()

    /** AdMob 앱 ID 형식: ca-app-pub-<16자리 숫자>~<10자리 숫자> */
    fun isValidAppId(id: String): Boolean = APP_ID_PATTERN.matches(id)

    /** AdMob 배너 광고 단위 ID 형식: ca-app-pub-<16자리 숫자>/<10자리 숫자> */
    fun isValidBannerId(id: String): Boolean = BANNER_ID_PATTERN.matches(id)

    /** 앱 ID와 배너 ID가 둘 다 Google 공식 테스트 ID인지 */
    fun isTestId(appId: String, bannerId: String): Boolean =
        appId == TEST_APP_ID && bannerId == TEST_BANNER_ID

    private val APP_ID_PATTERN = Regex("""ca-app-pub-\d{16}~\d{10}""")
    private val BANNER_ID_PATTERN = Regex("""ca-app-pub-\d{16}/\d{10}""")
}
