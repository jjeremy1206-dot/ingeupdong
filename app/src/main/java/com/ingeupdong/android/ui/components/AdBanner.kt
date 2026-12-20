package com.ingeupdong.android.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.ingeupdong.android.ads.AdsConfig

/**
 * 화면 최하단에 고정으로 놓는 Google AdMob 띠 배너(320×50).
 *
 * - 레이아웃 흐름 안에 배치하므로 콘텐츠를 가리지 않는다(목록은 `Modifier.weight(1f)` 로 위 공간만 사용).
 * - 광고 단위 ID는 빌드 시 주입된 [AdsConfig.bannerUnitId] 를 쓰며, 비어 있으면 아무것도 그리지 않는다.
 * - 화면이 사라질 때 [AdView.destroy] 로 리소스를 반환한다.
 */
@Composable
fun AdBanner(
    modifier: Modifier = Modifier,
    adUnitId: String = AdsConfig.bannerUnitId,
    enabled: Boolean = AdsConfig.bannerEnabled,
) {
    if (!enabled || adUnitId.isBlank()) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { context ->
                        AdView(context).apply {
                            setAdSize(AdSize.BANNER)
                            this.adUnitId = adUnitId
                            loadAd(AdRequest.Builder().build())
                        }
                    },
                    onRelease = { adView -> adView.destroy() },
                )
            }
        }
    }
}
