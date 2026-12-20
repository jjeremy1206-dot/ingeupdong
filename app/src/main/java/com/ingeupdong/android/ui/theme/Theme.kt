package com.ingeupdong.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 인급동 코랄 레드 팔레트 */
object IngeupColors {
    val Coral = Color(0xFFFF4B3E)
    val CoralDeep = Color(0xFFE5322D)
    val CoralLight = Color(0xFFFF7A59)
    val CoralSoft = Color(0xFFFFE9E5)
    val CoralPale = Color(0xFFFFF4F1)
    val Ink = Color(0xFF1D1B20)
    val SubInk = Color(0xFF6E6A75)
    val Bg = Color(0xFFFFF8F6)
    val CardBg = Color(0xFFFFFFFF)
    val Outline = Color(0xFFF0DED9)
    val ThumbPlaceholder = Color(0xFFF3EAE7)
    val Gold = Color(0xFFF2A93B)
    val Silver = Color(0xFFFF8A5C)
    val Bronze = Color(0xFFE9A23B)
    val RankPlainBg = Color(0xFFF7EEEB)
    /** 순위 상승 표시(빨강 계열) */
    val RankUp = Color(0xFFE5322D)
    /** 순위 하락 표시(파랑 계열) */
    val RankDown = Color(0xFF2F6FDE)
}

private val LightColors = lightColorScheme(
    primary = IngeupColors.Coral,
    onPrimary = Color.White,
    primaryContainer = IngeupColors.CoralSoft,
    onPrimaryContainer = IngeupColors.CoralDeep,
    secondary = IngeupColors.CoralDeep,
    onSecondary = Color.White,
    background = IngeupColors.Bg,
    onBackground = IngeupColors.Ink,
    surface = IngeupColors.CardBg,
    onSurface = IngeupColors.Ink,
    surfaceVariant = IngeupColors.CoralPale,
    onSurfaceVariant = IngeupColors.SubInk,
    outline = IngeupColors.Outline,
    outlineVariant = IngeupColors.Outline,
)

@Composable
fun IngeupDongTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content,
    )
}
