package com.shaniuchat.android.feature.chat.markdown

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.domain.markdown.MermaidRenderer

/**
 * Mermaid 代码块：banner 可在「图表 / 代码」之间切换。
 *
 * 官方 App 的形态（dex 中 `MarkdownMermaidDiagram.kt` + 官方文案资源
 * mermaid_switch_preview / mermaid_switch_code）：
 * banner 上的语言名换成两个切换按钮，默认停在「图表」，
 * 图表区有三种状态：生成中 / 渲染失败 / 图表为空。
 *
 * 流式容错沿用 chat-demo 的做法：流式期间渲染失败时保留已渲染出的图，
 * 不因后续片段非法而清空；结束后再失败才显示「渲染失败」。
 */
@Composable
fun MermaidCodeBlock(
    code: String,
    loading: Boolean,
    renderer: MermaidRenderer,
    dark: Boolean,
    onCopyCode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    var showDiagram by remember { mutableStateOf(true) }

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChatDimens.radiusSm))
            .background(colors.markdownCodeBlock),
    ) {
        // banner：图表 / 代码 切换
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MermaidSwitchButton(
                label = strings.mermaidSwitchPreview,
                active = showDiagram,
                onClick = { showDiagram = true },
            )
            Spacer(Modifier.width(6.dp))
            MermaidSwitchButton(
                label = strings.mermaidSwitchCode,
                active = !showDiagram,
                onClick = { showDiagram = false },
            )
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(ChatDimens.radiusXs))
                    .clickable { onCopyCode(code) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                DsIcon(
                    vector = OfficialIcons.Copy,
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                BasicText(
                    text = strings.copy,
                    style = TextStyle(color = colors.labelSecondary, fontSize = 12.sp),
                )
            }
        }

        // banner 与正文之间的分割线（官方为 #2D2D2D 的 1dp 线）
        Box(
            Modifier
                .fillMaxWidth()
                .height(ChatDimens.hairline)
                .background(colors.markdownInlineCode),
        )

        if (showDiagram) {
            MermaidDiagramArea(code = code, loading = loading, renderer = renderer, dark = dark)
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                BasicText(
                    text = code,
                    style = TextStyle(
                        color = colors.chatBodyText,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                )
            }
        }
    }
}

/** 图表区：位图 / 生成中 / 渲染失败 / 图表为空 */
@Composable
private fun MermaidDiagramArea(
    code: String,
    loading: Boolean,
    renderer: MermaidRenderer,
    dark: Boolean,
) {
    val strings = LocalStrings.current
    val density = LocalDensity.current

    var image by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }

    // 光栅化倍率取设备密度，保证 PNG 在 3x 屏上不糊
    val scale = with(density) { 1.dp.toPx() }.coerceAtLeast(1f)

    // loading 变化也要重跑：流式结束时用完整代码再试一次，
    // 否则中途失败的图会永远停在「生成中」
    LaunchedEffect(code, dark, scale, loading) {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) {
            image = null
            failed = false
            return@LaunchedEffect
        }
        when (val result = renderer.render(trimmed, dark, scale)) {
            is MermaidRenderer.MermaidResult.Success -> {
                image = result.bitmap
                failed = false
            }

            is MermaidRenderer.MermaidResult.Failure -> {
                // 流式期间失败：保留已渲染出的图，不清空；
                // 但要记住失败状态，流式结束后才提示「渲染失败」
                failed = true
            }
        }
    }

    val bitmap = image
    when {
        bitmap != null -> {
            // 图太高时按最大高度收缩，避免一张大图顶满整屏
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            )
        }

        code.isBlank() -> MermaidStatusText(strings.mermaidInlineEmpty)

        // 流式期间即使解析失败也继续显示「生成中」：此时源码还没收全，
        // 等流结束（loading=false）重试一次仍失败才提示「渲染失败」
        failed && !loading -> MermaidStatusText(strings.mermaidInlineFail)

        else -> MermaidStatusText(strings.mermaidInlineLoading)
    }
}

@Composable
private fun MermaidStatusText(text: String) {
    val colors = LocalChatColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                color = colors.labelSecondary,
                fontSize = 13.sp,
            ),
        )
    }
}

@Composable
private fun MermaidSwitchButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalChatColors.current
    val bg = if (active) colors.chipFill else Color.Transparent
    val fg = if (active) colors.brandText else colors.labelSecondary
    Box(
        Modifier
            .clip(RoundedCornerShape(ChatDimens.radiusXs))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        BasicText(
            text = label,
            style = TextStyle(color = fg, fontSize = 12.sp),
        )
    }
}
