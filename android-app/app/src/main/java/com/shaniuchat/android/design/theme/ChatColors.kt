package com.shaniuchat.android.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 设计变量。
 *
 * 数值译自 chat-demo 的 `src/app/theme.css`（`--dsw-static-*` 变量族），
 * 与官方 Web 端共用同一套色阶，故此处不再另行调色。
 *
 * P0 仅覆盖骨架所需 token；P1 补齐完整色阶、字号、行高、间距与圆角。
 */
@Immutable
data class ChatColors(
    /** 品牌主色 */
    val brand: Color,
    /** 页面底色 */
    val background: Color,
    /** 卡片/气泡等次级容器 */
    val surface: Color,
    /** 分隔线、边框 */
    val outline: Color,
    /** 主文本 */
    val textPrimary: Color,
    /** 次文本 */
    val textSecondary: Color,
    /** 三级文本 / 占位符 */
    val textTertiary: Color,
    /** 错误态 */
    val error: Color,
)

/** dsw-static-blue-500 */
private val DswBlue500 = Color(0xFF3964FE)

/** dsw-static-blue-450，深色模式下品牌色提亮 */
private val DswBlue450 = Color(0xFF5686FE)

/** dsw-static-blue-50 */
private val DswBlue50 = Color(0xFFEDF3FE)

/** dsw-static-blue-400，深色模式下的强调文字 */
private val DswBlue400 = Color(0xFF679EFE)

/** dsw-static-neutral-bluish-00 */
private val DswNeutral00 = Color(0xFFFFFFFF)

/** dsw-static-neutral-bluish-50 */
private val DswNeutral50 = Color(0xFFF9FAFB)

/** dsw-static-neutral-bluish-200 */
private val DswNeutral200 = Color(0xFFE1E5EE)

/** dsw-static-neutral-bluish-600 */
private val DswNeutral600 = Color(0xFF81858C)

/** dsw-static-neutral-bluish-800 */
private val DswNeutral800 = Color(0xFF353638)

/** dsw-static-neutral-bluish-850 */
private val DswNeutral850 = Color(0xFF2C2C2E)

/** dsw-static-neutral-bluish-950 */
private val DswNeutral950 = Color(0xFF151517)

/** dsw-static-neutral-bluish-1000 */
private val DswNeutral1000 = Color(0xFF0F1115)

/** dsw-static-red-600 */
private val DswRed600 = Color(0xFFEC1313)

/** dsw-static-red-400 */
private val DswRed400 = Color(0xFFF25A5A)

val LightChatColors = ChatColors(
    brand = DswBlue500,
    background = DswNeutral00,
    surface = DswBlue50,
    outline = DswNeutral200,
    textPrimary = DswNeutral1000,
    textSecondary = DswNeutral600,
    textTertiary = DswNeutral600,
    error = DswRed600,
)

val DarkChatColors = ChatColors(
    brand = DswBlue450,
    background = DswNeutral950,
    surface = DswNeutral850,
    outline = DswNeutral800,
    textPrimary = DswNeutral50,
    textSecondary = DswNeutral600,
    textTertiary = DswNeutral600,
    error = DswRed400,
)

/** 深色主题下的强调文字色，用于链接等场景 */
val DarkAccentText: Color = DswBlue400

val LocalChatColors = staticCompositionLocalOf { LightChatColors }
