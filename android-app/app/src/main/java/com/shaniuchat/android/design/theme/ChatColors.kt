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
    val chipFill: Color,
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
    val chatFill: Color,
    val chatBodyText: Color,
    val bubble: Color,
    val composerFill: Color,
    /** 编辑态输入卡顶部条（官方实测 #333333，比卡片本体 #242424 亮一层） */
    val composerHeaderFill: Color,
    /** 编辑态顶部条右端的圆形关闭钮底色（官方实测 #3D3D3D） */
    val composerHeaderButtonFill: Color,
    val inputMajor: Color,
    val selector: Color,
    val menu: Color,
    val tooltipBg: Color,
    val toastBg: Color,
    val sidebarFill: Color,
    val sidebarNavItemActiveAccent: Color,
    val sidebarNavItemHover: Color,

    // Markdown
    val codeKeyword: Color,
    val codeString: Color,
    val codeNumber: Color,
    val codeComment: Color,
    val codeFunction: Color,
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

// ── 官方 App 实测色 ──
// 品牌蓝取自 APK 资源表 color/primary：浅色 #426EFE、深色 #507BF2（比截屏取色更权威，
// 截图会受 Logo 渐变与抗锯齿影响）。其余中性色为 1156x2510 @480dpi 截屏取色。
private val AppBrand = Color(0xFF426EFE)
private val AppBrandDark = Color(0xFF507BF2)
private val AppGray = Color(0xFF8E9094)         // 分组标题 / 右侧值 / 箭头
private val AppLightBg = Color(0xFFF8F8F8)
private val AppLightCard = Color(0xFFFFFFFF)
private val AppLightText = Color(0xFF111111)
private val AppDarkBg = Color(0xFF1E1E1E)
private val AppDarkCard = Color(0xFF292929)
private val AppDarkCardHigh = Color(0xFF323232)
private val AppDarkText = Color(0xFFF8F8F8)
private val AppBrandSoft = Color(0xFFEDF1FE)    // 浅色模式下品牌色淡底

val LightChatColors = ChatColors(
    bgBase = AppLightBg,
    bgLayer2 = AppLightCard,
    bgLayer3 = AppLightCard,
    bgSkeleton = Color(0x0A000000),

    borderL1 = Color(0x0A000000),
    borderL2 = Color(0x1A000000),
    borderL3 = Color(0x1F000000),
    borderInverted = Color(0x00000000),

    brandPrimary = AppBrand,
    brandText = AppBrand,

    buttonPrimaryFill = AppBrand,
    buttonPrimaryHover = Color(0xFF4A69DB),
    buttonContrastFill = Neutral700,
    buttonElevatedFill = AppLightCard,
    chipFill = AppBrandSoft,
    buttonGhostActiveFill = Blue100,
    buttonGhostActiveHover = Blue300,
    buttonGhostActiveBorder = Blue300,

    interactiveBgHover = Color(0x0F000000),
    interactiveBgActive = Color(0x1A000000),
    interactiveBgHoverAccent = Color(0x24000000),
    interactiveBgHoverDanger = Color(0x0DEC1313),

    labelPrimary = AppLightText,
    labelSecondary = AppGray,
    labelTertiary = AppGray,
    labelCaption = AppGray,
    labelDimmed = Neutral200,
    labelPrimaryForeground = Neutral00,
    labelPrimaryInverted = Neutral00,

    // 对话页底色（浅色与设置页同底）
    chatFill = Neutral00,
    chatBodyText = AppLightText,
    // 用户气泡实测（官方 2.10.0 浅色）：#EEF3FD ≈ demo 的 Blue50 #EDF3FE
    bubble = Blue50,
    composerFill = AppLightCard,
    composerHeaderFill = Color(0xFFF2F2F4),
    composerHeaderButtonFill = Color(0xFFE4E5EA),
    inputMajor = AppLightCard,
    selector = AppLightBg,
    menu = AppLightCard,
    tooltipBg = Color(0xFF3A3A3A),
    toastBg = Color(0xFF3A3A3A),
    sidebarFill = AppLightBg,
    sidebarNavItemActiveAccent = AppBrandSoft,
    sidebarNavItemHover = Color(0xFFEFEFEF),

    codeKeyword = Color(0xFFA626A4),
    codeString = Color(0xFF50A14F),
    codeNumber = Color(0xFF986801),
    codeComment = Color(0xFFA0A1A7),
    codeFunction = Color(0xFF4078F2),
    markdownCitation = Neutral100,
    markdownCodeBlock = Color(0xFFF5F5F5),
    markdownCodeBlockBanner = Color(0xFFF5F5F5),
    markdownInlineCode = Color(0xFFF0F0F0),
    markdownPlaceholder = Color(0xFFF5F5F5),
    markdownTag = Color(0xFFF0F0F0),

    stateErrorPrimary = Red600,
    stateErrorSecondary = Red400,
)

val DarkChatColors = ChatColors(
    bgBase = AppDarkBg,
    bgLayer2 = AppDarkCard,
    bgLayer3 = AppDarkCardHigh,
    bgSkeleton = Color(0x14FFFFFF),

    borderL1 = Color(0x0FFFFFFF),
    borderL2 = Color(0x1FFFFFFF),
    borderL3 = Color(0x29FFFFFF),
    borderInverted = Color(0x0FFFFFFF),

    brandPrimary = AppBrandDark,
    brandText = Color(0xFF7298F7),

    buttonPrimaryFill = AppBrandDark,
    buttonPrimaryHover = Color(0xFF6B8DF6),
    buttonContrastFill = AppDarkText,
    buttonElevatedFill = AppDarkCardHigh,
    // 官方 chip 常态即蓝底蓝字（#2A3141），激活态更亮（#3D4B70）
    chipFill = Color(0xFF2A3141),
    buttonGhostActiveFill = Color(0xFF3D4B70),
    buttonGhostActiveHover = Color(0xFF4A5B8C),
    buttonGhostActiveBorder = Color(0xFF4A5B8C),

    interactiveBgHover = Color(0x14FFFFFF),
    interactiveBgActive = Color(0x24FFFFFF),
    interactiveBgHoverAccent = Color(0x3DFFFFFF),
    interactiveBgHoverDanger = Color(0x26F25A5A),

    labelPrimary = AppDarkText,
    labelSecondary = AppGray,
    labelTertiary = AppGray,
    labelCaption = AppGray,
    labelDimmed = Color(0xFF4A4A4A),
    labelPrimaryForeground = Neutral00,
    labelPrimaryInverted = AppDarkCardHigh,

    // 官方对话页比设置页更暗一层（实测 #0F0F0F vs #1E1E1E），正文为带蓝调的 #E1E2EB
    chatFill = Color(0xFF0F0F0F),
    chatBodyText = Color(0xFFE1E2EB),
    // 用户气泡实测（官方 2.10.0 深色）：#333333，比设置页卡片 #292929 亮
    bubble = Color(0xFF333333),
    // 官方输入卡片实测 #242424，与设置页卡片 #292929 不同
    composerFill = Color(0xFF242424),
    composerHeaderFill = Color(0xFF333333),
    composerHeaderButtonFill = Color(0xFF3D3D3D),
    inputMajor = AppDarkCard,
    selector = Color(0xFF383838),
    menu = Color(0xFF3C3C3D),
    tooltipBg = Color(0xFF383838),
    toastBg = Color(0xFF383838),
    // 官方侧边栏用比主背景更暗的一层（#0F0F0F vs #1E1E1E）形成层次
    sidebarFill = Color(0xFF0F0F0F),
    sidebarNavItemActiveAccent = AppDarkCardHigh,
    sidebarNavItemHover = AppDarkCard,

    // 代码块实测：容器 #1E1E1E，banner 与正文之间一条 #2D2D2D 的 1dp 分割线
    codeKeyword = Color(0xFFC678DD),
    codeString = Color(0xFF98C379),
    codeNumber = Color(0xFFD19A66),
    codeComment = Color(0xFF5C6370),
    codeFunction = Color(0xFF61AFEF),
    markdownCitation = Color(0xFF1E1E1E),
    markdownCodeBlock = Color(0xFF1E1E1E),
    markdownCodeBlockBanner = Color(0xFF1E1E1E),
    markdownInlineCode = Color(0xFF2D2D2D),
    markdownPlaceholder = Color(0xFF1E1E1E),
    markdownTag = Color(0xFF2D2D2D),

    stateErrorPrimary = Red400,
    stateErrorSecondary = Red400,
)

val LocalChatColors = staticCompositionLocalOf { LightChatColors }
