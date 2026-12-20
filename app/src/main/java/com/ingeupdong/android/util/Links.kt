package com.ingeupdong.android.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/** 앱에서 여는 외부 웹 주소. */
object AppLinks {
    /** 개인정보처리방침 (public/privacy.html → gh-pages 루트) */
    const val PRIVACY_POLICY_URL = "https://jjeremy1206-dot.github.io/ingeupdong/privacy.html"

    /** 설정한 주소를 브라우저(또는 해당 앱)로 연다. 열 수 없으면 false. */
    fun openUrl(context: Context, url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    /** 개인정보처리방침을 브라우저로 연다. */
    fun openPrivacyPolicy(context: Context): Boolean = openUrl(context, PRIVACY_POLICY_URL)
}
