package com.shaniuchat.android.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 设计变量（alias 层）。
 *
 * 字段命名与取值译自 chat-demo 的 `src/app/theme.css`（`--dsw-alias-*` / `--dsw-specific-*`），
 * 与官方 Web 端共用同一套语义，故不做二次调色。
 *
 * 约定：业务代码只引用 alias 层字段，不直接使用色阶常量——
 * 后续若扩展主题，只需替换两组 ChatColors 实例。
 */
@Immutable
data class ChatColors(
    // 背景
    val bgBase: Color,
    val bgLayer2: Color,
    val bgLayer3: Color,
    val bgSkeleton: Color,

    // 边框
    val borderL1: Color,
    val borderL2: Color,
    val borderL3: Color,
    val borderInverted: Color,

    // 品牌
    val brandPrimary: Color,
    val brandText: Color,

    // 按钮
    val buttonPrimaryFill: Color,
    val buttonPrimaryHover: Color,
    val buttonContrastFill: Color,
    val buttonElevatedFill: Color,
    val buttonGhostActiveFill: Color,
    val buttonGhostActiveHover: Color,
    val buttonGhostActiveBorder: Color,

    // 交互态
    val interactiveBgHover: Color,
    val interactiveBgActive: Color,
    val interactiveBgHoverAccent: Color,
    val interactiveBgHoverDanger: Color,

    // 文本
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val labelCaption: Color,
    val labelDimmed: Color,
    val labelPrimaryForeground: Color,
    val labelPrimaryInverted: Color,

    // 对话与容器
    val bubble: Color,
    val inputMajor: Color,
    val selector: Color,
    val menu: Color,
    val tooltipBg: Color,
    val toastBg: Color,
    val sidebarFill: Color,
    val sidebarNavItemActiveAccent: Color,
    val sidebarNavItemHover: Color,

    // Markdown
    val markdownCitation: Color,
    val markdownCodeBlock: Color,
    val markdownCodeBlockBanner: Color,
    val markdownInlineCode: Color,
    val markdownPlaceholder: Color,
    val markdownTag: Color,

    // 状态
    val stateErrorPrimary: Color,
    val stateErrorSecondary: Color,
)

// ── 色阶原值（--dsw-static-*） ──

private val Blue50 = Color(0xFFEDF3FE)
private val Blue100 = Color(0xFFE4EDFD)
private val Blue300 = Color(0xFFB7C8FE)
private val Blue400 = Color(0xFF679EFE)
private val Blue450 = Color(0xFF5686FE)
private val Blue500 = Color(0xFF3964FE)
private val Blue600 = Color(0xFF4868B2)
private val Blue800 = Color(0xFF34415B)
private val Blue900 = Color(0xFF283142)

private val Neutral00 = Color(0xFFFFFFFF)
private val Neutral50 = Color(0xFFF9FAFB)
private val Neutral60 = Color(0xFFF9FAFB)
private val Neutral75 = Color(0xFFF1F3F5)
private val Neutral100 = Color(0xFFEBEEF2)
private val Neutral200 = Color(0xFFE1E5EE)
private val Neutral300 = Color(0xFFCFD3D6)
private val Neutral400 = Color(0xFFADB2B8)
private val Neutral600 = Color(0xFF81858C)
private val Neutral700 = Color(0xFF61666B)
private val Neutral750 = Color(0xFF43454A)
private val Neutral800 = Color(0xFF353638)
private val Neutral850 = Color(0xFF2C2C2E)
private val Neutral900 = Color(0xFF1B1B1C)
private val Neutral950 = Color(0xFF151517)
private val Neutral1000 = Color(0xFF0F1115)

private val Red400 = Color(0xFFF25A5A)
private val Red600 = Color(0xFFEC1313)

val LightChatColors = ChatColors(
    bgBase = Neutral00,
    bgLayer2 = Neutral00,
    bgLayer3 = Neutral00,
    bgSkeleton = Color(0x0A000000),

    borderL1 = Color(0x0A000000),
    borderL2 = Color(0x1A000000),
    borderL3 = Color(0x1F000000),
    borderInverted = Color(0x00000000),

    brandPrimary = Blue500,
    brandText = Blue500,

    buttonPrimaryFill = Blue500,
    buttonPrimaryHover = Blue450,
    buttonContrastFill = Neutral700,
    buttonElevatedFill = Neutral00,
    buttonGhostActiveFill = Blue50,
    buttonGhostActiveHover = Blue100,
    buttonGhostActiveBorder = Blue300,

    interactiveBgHover = Color(0x0F263148),
    interactiveBgActive = Color(0x1A263148),
    interactiveBgHoverAccent = Color(0x24263148),
    interactiveBgHoverDanger = Color(0x0DEC1313),

    labelPrimary = Neutral1000,
    labelSecondary = Neutral700,
    labelTertiary = Neutral600,
    labelCaption = Neutral400,
    labelDimmed = Neutral200,
    labelPrimaryForeground = Neutral00,
    labelPrimaryInverted = Neutral00,

    bubble = Blue50,
    inputMajor = Neutral00,
    selector = Neutral75,
    menu = Neutral00,
    tooltipBg = Neutral850,
    toastBg = Neutral800,
    sidebarFill = Neutral50,
    sidebarNavItemActiveAccent = Blue100,
    sidebarNavItemHover = Neutral75,

    markdownCitation = Neutral100,
    markdownCodeBlock = Neutral50,
    markdownCodeBlockBanner = Neutral50,
    markdownInlineCode = Neutral100,
    markdownPlaceholder = Neutral60,
    markdownTag = Neutral75,

    stateErrorPrimary = Red600,
    stateErrorSecondary = Red400,
)

val DarkChatColors = ChatColors(
    bgBase = Neutral950,
    bgLayer2 = Neutral850,
    bgLayer3 = Neutral800,
    bgSkeleton = Color(0x14FFFFFF),

    borderL1 = Color(0x0FFFFFFF),
    borderL2 = Color(0x1FFFFFFF),
    borderL3 = Color(0x29FFFFFF),
    borderInverted = Color(0x0FFFFFFF),

    brandPrimary = Blue450,
    brandText = Blue400,

    buttonPrimaryFill = Blue450,
    buttonPrimaryHover = Blue500,
    buttonContrastFill = Neutral50,
    buttonElevatedFill = Neutral750,
    buttonGhostActiveFill = Blue900,
    buttonGhostActiveHover = Blue800,
    buttonGhostActiveBorder = Blue600,

    interactiveBgHover = Color(0x14FFFFFF),
    interactiveBgActive = Color(0x24FFFFFF),
    interactiveBgHoverAccent = Color(0x3DFFFFFF),
    interactiveBgHoverDanger = Color(0x26F25A5A),

    labelPrimary = Neutral50,
    labelSecondary = Neutral300,
    labelTertiary = Neutral400,
    labelCaption = Neutral600,
    labelDimmed = Neutral750,
    labelPrimaryForeground = Neutral00,
    labelPrimaryInverted = Neutral800,

    bubble = Neutral850,
    inputMajor = Neutral850,
    selector = Neutral750,
    menu = Neutral800,
    tooltipBg = Neutral750,
    toastBg = Neutral750,
    sidebarFill = Neutral900,
    sidebarNavItemActiveAccent = Neutral800,
    sidebarNavItemHover = Neutral850,

    markdownCitation = Neutral800,
    markdownCodeBlock = Neutral900,
    markdownCodeBlockBanner = Neutral850,
    markdownInlineCode = Neutral850,
    markdownPlaceholder = Neutral850,
    markdownTag = Neutral850,

    stateErrorPrimary = Red400,
    stateErrorSecondary = Red400,
)

val LocalChatColors = staticCompositionLocalOf { LightChatColors }
