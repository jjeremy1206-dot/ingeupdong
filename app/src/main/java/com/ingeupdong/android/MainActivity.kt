package com.ingeupdong.android

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ingeupdong.android.notifications.NotificationTarget
import com.ingeupdong.android.ui.InguepDongApp
import com.ingeupdong.android.ui.theme.IngeupDongTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** 알림을 탭해 들어왔을 때 이동할 화면 지정(국내/국외 · 일간). 없으면 null. */
    private val navTargets = MutableStateFlow<NotificationTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 앱이 항상 밝은 배경이라 시스템 바 아이콘도 항상 어두운 색으로 고정한다.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        // 앱이 꺼져 있다가 알림 탭으로 열리면 인텐트의 목적지(국내/국외 · 일간)를 읽는다.
        navTargets.value = NotificationTarget.fromIntent(intent)
        setContent {
            val navTarget by navTargets.collectAsState()
            IngeupDongTheme {
                InguepDongApp(
                    navTarget = navTarget,
                    onNavTargetHandled = {
                        navTargets.value = null
                        clearNotificationExtras()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationTarget.fromIntent(intent)?.let { navTargets.value = it }
    }

    /** 한 번 처리한 알림 목적지가 화면 회전 등으로 다시 적용되지 않게 인텐트에서 지운다. */
    private fun clearNotificationExtras() {
        intent?.removeExtra(NotificationTarget.EXTRA_REGION)
        intent?.removeExtra(NotificationTarget.EXTRA_PERIOD)
        intent?.removeExtra(NotificationTarget.EXTRA_VIDEO_ID)
        intent?.removeExtra(NotificationTarget.EXTRA_CATEGORY)
    }
}
