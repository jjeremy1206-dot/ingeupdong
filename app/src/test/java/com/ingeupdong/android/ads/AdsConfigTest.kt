package com.ingeupdong.android.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AdMob 설정값 검증.
 * - 빌드에 주입된(기본값은 Google 공식 테스트 ID) 앱 ID·배너 ID가 AdMob 형식인지 확인한다.
 * - local.properties / gradle.properties 로 실제 ID를 넣어도 형식 검사는 그대로 통과해야 한다.
 */
class AdsConfigTest {

    @Test
    fun `공식 테스트 ID 상수는 AdMob 형식이다`() {
        assertEquals("ca-app-pub-3940256099942544~3347511713", AdsConfig.TEST_APP_ID)
        assertEquals("ca-app-pub-3940256099942544/6300978111", AdsConfig.TEST_BANNER_ID)
        assertTrue(AdsConfig.isValidAppId(AdsConfig.TEST_APP_ID))
        assertTrue(AdsConfig.isValidBannerId(AdsConfig.TEST_BANNER_ID))
    }

    @Test
    fun `빌드에 주입된 AdMob 앱 ID와 배너 ID는 비어 있지 않고 형식이 맞다`() {
        assertTrue("ADMOB_APP_ID 가 비어 있다", AdsConfig.appId.isNotBlank())
        assertTrue("ADMOB_BANNER_ID 가 비어 있다", AdsConfig.bannerUnitId.isNotBlank())
        assertTrue("앱 ID 형식 오류: ${AdsConfig.appId}", AdsConfig.isValidAppId(AdsConfig.appId))
        assertTrue("배너 ID 형식 오류: ${AdsConfig.bannerUnitId}", AdsConfig.isValidBannerId(AdsConfig.bannerUnitId))
        assertTrue("배너 표시가 켜져 있어야 한다", AdsConfig.bannerEnabled)
    }

    @Test
    fun `기본 빌드는 Google 공식 테스트 ID로 테스트 모드다`() {
        if (AdsConfig.appId == AdsConfig.TEST_APP_ID && AdsConfig.bannerUnitId == AdsConfig.TEST_BANNER_ID) {
            assertTrue(AdsConfig.isTestMode)
        } else {
            // 실제 ID를 넣어 빌드한 경우: 테스트 ID와 달라야 하고 형식은 맞아야 한다
            assertFalse(AdsConfig.isTestMode)
            assertTrue(AdsConfig.isValidAppId(AdsConfig.appId))
            assertTrue(AdsConfig.isValidBannerId(AdsConfig.bannerUnitId))
        }
    }

    @Test
    fun `테스트 ID 판별은 앱 ID와 배너 ID가 둘 다 테스트 ID일 때만 참이다`() {
        assertTrue(AdsConfig.isTestId(AdsConfig.TEST_APP_ID, AdsConfig.TEST_BANNER_ID))
        assertFalse(AdsConfig.isTestId("ca-app-pub-1234567890123456~1234567890", AdsConfig.TEST_BANNER_ID))
        assertFalse(AdsConfig.isTestId(AdsConfig.TEST_APP_ID, "ca-app-pub-1234567890123456/1234567890"))
    }

    @Test
    fun `형식이 어긋난 ID는 거부한다`() {
        assertFalse(AdsConfig.isValidAppId(""))
        assertFalse(AdsConfig.isValidAppId("ca-app-pub-3940256099942544/6300978111"))
        assertFalse(AdsConfig.isValidAppId("ca-app-pub-123~456"))
        assertFalse(AdsConfig.isValidBannerId("ca-app-pub-3940256099942544~3347511713"))
        assertFalse(AdsConfig.isValidBannerId("ca-app-pub-3940256099942544/6300978111 "))
        assertFalse(AdsConfig.isValidBannerId("ca-app-pub-39402560999425446300978111"))
    }
}
