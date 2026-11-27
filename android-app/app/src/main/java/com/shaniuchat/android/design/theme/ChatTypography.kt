package com.shaniuchat.android.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 排版。
 *
 * 字号/行高/字重逐条译自 `theme.css` 的 `--dsw-font-*`。
 * CSS 的 px 直接映射为 sp：这样用户调整系统字体大小时界面会跟随缩放，
 * 与 Web 端受浏览器字号设置影响的行为一致。
 */
@Immutable
data class ChatTypography(
    /** markdown-h1 · 700 24/34 */
    val h1: TextStyle,
    /** markdown-h2 · 700 22/32 */
    val h2: TextStyle,
    /** markdown-h3 · 700 20/30 */
    val h3: TextStyle,
    /** markdown-h4 · 600 16/28 */
    val h4: TextStyle,
    /** markdown-base · 16/28 */
    val body: TextStyle,
    /** markdown-base-strong · 600 16/28 */
    val bodyStrong: TextStyle,
    /** markdown-table · 15/25 */
    val table: TextStyle,
    /** markdown-table-head · 500 15/25 */
    val tableHead: TextStyle,
    /** markdown-small · 14/24 */
    val small: TextStyle,
    /** markdown-small-strong · 600 14/24 */
    val smallStrong: TextStyle,
    /** markdown-code · 14/22 */
    val code: TextStyle,
    /** markdown-code-block · 13/22 */
    val codeBlock: TextStyle,
    /** s-strong-14 · 500 14/22 */
    val labelMedium: TextStyle,
    /** xs-13 · 13/20 */
    val caption: TextStyle,
)

private val Sans = FontFamily.Default

private val Mono = FontFamily.Monospace

val DefaultChatTypography = ChatTypography(
    h1 = TextStyle(fontFamily = Sans, fontSize = 24.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    h2 = TextStyle(fontFamily = Sans, fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    h3 = TextStyle(fontFamily = Sans, fontSize = 20.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    h4 = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    body = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 28.sp),
    bodyStrong = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    table = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 25.sp),
    tableHead = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium),
    small = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 24.sp),
    smallStrong = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    code = TextStyle(fontFamily = Mono, fontSize = 14.sp, lineHeight = 22.sp),
    codeBlock = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    caption = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 20.sp),
)

val LocalChatTypography = staticCompositionLocalOf { DefaultChatTypography }
