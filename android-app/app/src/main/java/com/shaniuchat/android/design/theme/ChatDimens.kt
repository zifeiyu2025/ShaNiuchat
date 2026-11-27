package com.shaniuchat.android.design.theme

import androidx.compose.ui.unit.dp

/**
 * 尺寸与间距。
 *
 * 控件高度直接对应 `theme.css` 的 `--ds-control-height-*`（44/40/36/32/28）。
 * 间距采用 4 的倍数栅格。
 */
object ChatDimens {
    // 控件高度
    val controlXl = 44.dp
    val controlL = 40.dp
    val controlM = 36.dp
    val controlS = 32.dp
    val controlXs = 28.dp

    // 圆角
    val radiusXs = 6.dp
    val radiusSm = 8.dp
    val radiusMd = 12.dp
    val radiusLg = 16.dp
    val radiusXl = 24.dp
    val radiusFull = 999.dp

    // 间距
    val spaceXxs = 2.dp
    val spaceXs = 4.dp
    val spaceSm = 8.dp
    val spaceMd = 12.dp
    val spaceLg = 16.dp
    val spaceXl = 20.dp
    val spaceXxl = 24.dp
    val spaceHuge = 32.dp

    // 页面留白
    val pageHorizontal = 16.dp
    val pageVertical = 12.dp

    // 细线
    val hairline = 1.dp
}
