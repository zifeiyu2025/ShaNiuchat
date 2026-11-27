package com.shaniuchat.android.design.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** 主题模式，与设置项的「浅色 / 深色 / 跟随系统」对应 */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * 应用主题。
 *
 * 不引入 Material3：官方 APK 的 dex 中 `androidx.compose.material3` 引用数为 0，
 * 组件全部自绘。此处只做设计变量注入，并把系统栏图标明暗与主题对齐。
 */
@Composable
fun ChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkChatColors else LightChatColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                // 深色底需要浅色图标，故取反
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalChatColors provides colors,
        LocalChatTypography provides DefaultChatTypography,
        LocalIsDarkTheme provides darkTheme,
        content = content,
    )
}

/**
 * 当前是否为深色主题。
 *
 * Mermaid 需要按主题选择 `dark` / `default` 渲染配置，
 * 因此单独提供一个 CompositionLocal，而不是让调用方去比对色值。
 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }
