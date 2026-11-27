package com.shaniuchat.android.design.component

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 矢量图标。
 *
 * 图标本体取自官方 APK 的 drawable（见 design/icon/OfficialIcons.kt），
 * 此处只负责着色与尺寸，避免各业务代码重复写 Image + ColorFilter。
 */
@Composable
fun DsIcon(
    vector: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Image(
        imageVector = vector,
        contentDescription = null,
        modifier = modifier,
        colorFilter = ColorFilter.tint(tint),
    )
}
