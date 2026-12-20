package com.ingeupdong.android.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLinksTest {

    @Test
    fun privacyPolicyUrl_pointsToGithubPagesPrivacyHtml() {
        assertEquals(
            "https://jjeremy1206-dot.github.io/ingeupdong/privacy.html",
            AppLinks.PRIVACY_POLICY_URL,
        )
        assertTrue(AppLinks.PRIVACY_POLICY_URL.startsWith("https://"))
    }
}
