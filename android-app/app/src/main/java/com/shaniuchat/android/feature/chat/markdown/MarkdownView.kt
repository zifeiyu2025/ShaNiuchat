package com.shaniuchat.android.feature.chat.markdown

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.ClickableText
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.ChatColors
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.domain.markdown.LatexRenderer
import com.shaniuchat.android.domain.markdown.MdAlign
import com.shaniuchat.android.domain.markdown.MdBlock
import com.shaniuchat.android.domain.markdown.MdInline
import com.shaniuchat.android.domain.markdown.MdListItem
import com.shaniuchat.android.domain.markdown.MermaidRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Markdown 渲染。
 *
 * 全部用 Compose 原生绘制，不引任何 UI 组件库——官方 APK 本身也不使用 material3，
 * 组件结构与配色直接对齐官方实测值：
 * - 对话页底色 #0F0F0F，正文 #E1E2EB（带蓝调），16sp / 行高 26sp
 * - 代码块容器 #1E1E1E，圆角 8dp，banner 与正文间一条 #2D2D2D 的 1dp 分割线
 * - 代码等宽 13sp，不换行，横向滚动
 */
@Composable
fun MarkdownView(
    blocks: List<MdBlock>,
    modifier: Modifier = Modifier,
    textColor: Color = LocalChatColors.current.chatBodyText,
    textSize: androidx.compose.ui.unit.TextUnit = 16.sp,
    onLinkClick: (String) -> Unit = {},
    onCitationClick: (Int) -> Unit = {},
    onCopyCode: (String) -> Unit = {},
    mermaidRenderer: MermaidRenderer? = null,
    dark: Boolean = false,
    loading: Boolean = false,
) {
    if (blocks.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            if (index > 0) {
                Spacer(Modifier.height(ChatDimens.spaceMd))
            }
            BlockView(
                block = block,
                textColor = textColor,
                textSize = textSize,
                onLinkClick = onLinkClick,
                onCitationClick = onCitationClick,
                onCopyCode = onCopyCode,
                mermaidRenderer = mermaidRenderer,
                dark = dark,
                loading = loading,
            )
        }
    }
}

@Composable
private fun BlockView(
    block: MdBlock,
    textColor: Color,
    textSize: androidx.compose.ui.unit.TextUnit,
    onLinkClick: (String) -> Unit,
    onCitationClick: (Int) -> Unit,
    onCopyCode: (String) -> Unit,
    mermaidRenderer: MermaidRenderer? = null,
    dark: Boolean = false,
    loading: Boolean = false,
) {
    val colors = LocalChatColors.current
    when (block) {
        is MdBlock.Paragraph -> ParagraphView(block, textColor, textSize, onLinkClick, onCitationClick)

        is MdBlock.Heading -> {
            Column {
                Spacer(Modifier.height(ChatDimens.spaceSm))
                InlineText(
                    inlines = block.inlines,
                    style = headingStyle(block.level, textColor, textSize),
                    onLinkClick = onLinkClick,
                    onCitationClick = onCitationClick,
                )
            }
        }

        is MdBlock.CodeBlock -> CodeBlockView(
            block = block,
            onCopyCode = onCopyCode,
            mermaidRenderer = mermaidRenderer,
            dark = dark,
            loading = loading,
        )

        is MdBlock.Quote -> {
            Row(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .width(3.dp)
                        .heightIn(min = 20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.borderL3),
                )
                Spacer(Modifier.width(ChatDimens.spaceSm))
                Column(Modifier.weight(1f)) {
                    block.blocks.forEach { inner ->
                        BlockView(
                            inner, textColor, textSize, onLinkClick, onCitationClick, onCopyCode,
                            mermaidRenderer, dark, loading,
                        )
                    }
                }
            }
        }

        is MdBlock.BulletList -> ListView(
            items = block.items,
            ordered = false,
            start = 1,
            textColor = textColor,
            textSize = textSize,
            onLinkClick = onLinkClick,
            onCitationClick = onCitationClick,
            onCopyCode = onCopyCode,
            mermaidRenderer = mermaidRenderer,
            dark = dark,
            loading = loading,
        )

        is MdBlock.OrderedList -> ListView(
            items = block.items,
            ordered = true,
            start = block.start,
            textColor = textColor,
            textSize = textSize,
            onLinkClick = onLinkClick,
            onCitationClick = onCitationClick,
            onCopyCode = onCopyCode,
            mermaidRenderer = mermaidRenderer,
            dark = dark,
            loading = loading,
        )

        is MdBlock.Table -> TableView(block)

        is MdBlock.Math -> MathView(block.latex)

        MdBlock.Rule -> {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(ChatDimens.hairline)
                    .background(colors.borderL2),
            )
        }
    }
}

// ── 段落与行内 ──

@Composable
private fun ParagraphView(
    block: MdBlock.Paragraph,
    textColor: Color,
    textSize: androidx.compose.ui.unit.TextUnit,
    onLinkClick: (String) -> Unit,
    onCitationClick: (Int) -> Unit,
) {
    InlineText(
        inlines = block.inlines,
        style = bodyStyle(textColor, textSize),
        onLinkClick = onLinkClick,
        onCitationClick = onCitationClick,
    )
}

@Composable
private fun InlineText(
    inlines: List<MdInline>,
    style: TextStyle,
    onLinkClick: (String) -> Unit,
    onCitationClick: (Int) -> Unit,
) {
    val colors = LocalChatColors.current
    val built = remember(inlines, style, colors) { buildInline(inlines, style, colors) }

    ClickableText(
        text = built.text,
        style = style,
        modifier = Modifier.fillMaxWidth(),
        onClick = { offset ->
            val link = built.links.firstOrNull { offset in it.first }
            if (link != null) {
                onLinkClick(link.second)
            } else {
                val citation = built.citations.firstOrNull { offset in it.first }
                if (citation != null) onCitationClick(citation.second)
            }
        },
    )
}

/** 行内构建结果：富文本 + 链接区间 + 引用区间（供点击命中） */
private class InlineResult(
    val text: AnnotatedString,
    val links: List<Pair<IntRange, String>>,
    val citations: List<Pair<IntRange, Int>>,
)

private fun buildInline(
    inlines: List<MdInline>,
    base: TextStyle,
    colors: ChatColors,
): InlineResult {
    val builder = AnnotatedString.Builder()
    val links = mutableListOf<Pair<IntRange, String>>()
    val citations = mutableListOf<Pair<IntRange, Int>>()

    fun walk(nodes: List<MdInline>) {
        nodes.forEach { node ->
            when (node) {
                is MdInline.Text -> builder.append(node.text)

                is MdInline.Code -> {
                    builder.pushStyle(
                        SpanStyle(
                            background = colors.markdownInlineCode,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                        ),
                    )
                    builder.append(node.text)
                    builder.pop()
                }

                is MdInline.Strong -> {
                    builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    walk(node.children)
                    builder.pop()
                }

                is MdInline.Emph -> {
                    builder.pushStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                    walk(node.children)
                    builder.pop()
                }

                is MdInline.Deleted -> {
                    builder.pushStyle(SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough))
                    walk(node.children)
                    builder.pop()
                }

                is MdInline.Link -> {
                    val start = builder.length
                    builder.pushStyle(
                        SpanStyle(
                            color = colors.brandText,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        ),
                    )
                    walk(node.label)
                    builder.pop()
                    links += (start until builder.length) to node.href
                }

                is MdInline.Citation -> {
                    val start = builder.length
                    // 官方角标：纯数字、小号、上标，不带方括号
                    builder.pushStyle(
                        SpanStyle(
                            // 官方角标为浅灰纯数字，无方括号、无底色
                            color = colors.labelTertiary,
                            fontSize = 11.sp,
                            baselineShift = BaselineShift.Superscript,
                        ),
                    )
                    builder.append(node.index.toString())
                    builder.pop()
                    citations += (start until builder.length) to node.index
                }

                is MdInline.Math -> {
                    builder.pushStyle(SpanStyle(fontFamily = FontFamily.Monospace))
                    builder.append(node.latex)
                    builder.pop()
                }

                MdInline.Break -> builder.append('\n')
            }
        }
    }

    walk(inlines)
    return InlineResult(builder.toAnnotatedString(), links, citations)
}

private fun bodyStyle(
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
) = TextStyle(
    color = color,
    fontSize = fontSize,
    lineHeight = fontSize * 1.625f,
)

private fun headingStyle(
    level: Int,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
) = TextStyle(
    color = color,
    fontSize = when (level) {
        1 -> fontSize * 1.375f
        2 -> fontSize * 1.1875f
        3 -> fontSize * 1.0625f
        else -> fontSize
    },
    lineHeight = fontSize * 1.5f,
    fontWeight = FontWeight.Bold,
)

// ── 代码块 ──

@Composable
private fun CodeBlockView(
    block: MdBlock.CodeBlock,
    onCopyCode: (String) -> Unit,
    mermaidRenderer: MermaidRenderer? = null,
    dark: Boolean = false,
    loading: Boolean = false,
) {
    // mermaid 代码块单独走图表渲染（官方 App 同款形态）
    if (block.info.equals("mermaid", ignoreCase = true) && mermaidRenderer != null) {
        MermaidCodeBlock(
            code = block.code,
            loading = loading,
            renderer = mermaidRenderer,
            dark = dark,
            onCopyCode = onCopyCode,
        )
        return
    }

    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val scroll = rememberScrollState()

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChatDimens.radiusSm))
            .background(colors.markdownCodeBlock),
    ) {
        // banner：左侧语言名，右侧复制
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = block.info.ifBlank { "text" },
                style = TextStyle(
                    color = colors.labelSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                ),
            )
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(ChatDimens.radiusXs))
                    .clickable { onCopyCode(block.code) }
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

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            BasicText(
                // 按语言做语法着色；未识别的语言原样显示
                text = SyntaxHighlighter.highlight(block.code, block.info, colors),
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

// ── 列表 ──

@Composable
private fun ListView(
    items: List<MdListItem>,
    ordered: Boolean,
    start: Int,
    textColor: Color,
    textSize: androidx.compose.ui.unit.TextUnit,
    onLinkClick: (String) -> Unit,
    onCitationClick: (Int) -> Unit,
    onCopyCode: (String) -> Unit,
    mermaidRenderer: MermaidRenderer? = null,
    dark: Boolean = false,
    loading: Boolean = false,
) {
    val colors = LocalChatColors.current
    Column(Modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
            if (index > 0) Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                // 标记列：行高必须与正文一致，否则标记会因基线偏移而单独占一行
                Box(Modifier.width(18.dp), contentAlignment = Alignment.TopStart) {
                    val markerStyle = TextStyle(
                        color = colors.labelSecondary,
                        fontSize = textSize,
                        lineHeight = textSize * 1.625f,
                    )
                    when {
                        item.task != null -> BasicText(
                            text = if (item.task) "☑" else "☐",
                            style = markerStyle.copy(fontSize = 15.sp),
                        )

                        ordered -> BasicText(
                            text = "${start + index}.",
                            style = markerStyle,
                        )

                        else -> BasicText(
                            text = "•",
                            style = markerStyle,
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    item.blocks.forEach { inner ->
                        BlockView(
                            inner, textColor, textSize, onLinkClick, onCitationClick, onCopyCode,
                            mermaidRenderer, dark, loading,
                        )
                    }
                }
            }
        }
    }
}

// ── 表格 ──

@Composable
private fun TableView(block: MdBlock.Table) {
    val colors = LocalChatColors.current
    val scroll = rememberScrollState()

    // 注意：horizontalScroll 会给出无限宽约束，此时 Row 内的 weight(1f) 宽度会被算成 0，
    // 导致单元格文字被完全压没。因此表格列宽按内容撑开并设最小宽度，不使用 weight。
    Column(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll),
    ) {
        // 表头
        Row {
            block.header.forEachIndexed { index, cell ->
                TableCell(cell, block.aligns.getOrElse(index) { MdAlign.Start }, header = true)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(ChatDimens.hairline)
                .background(colors.borderL2),
        )
        block.rows.forEach { row ->
            Row {
                row.forEachIndexed { index, cell ->
                    TableCell(cell, block.aligns.getOrElse(index) { MdAlign.Start }, header = false)
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    inlines: List<MdInline>,
    align: MdAlign,
    header: Boolean,
) {
    val colors = LocalChatColors.current
    val style = TextStyle(
        color = colors.chatBodyText,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = when (align) {
            MdAlign.Start -> TextAlign.Start
            MdAlign.Center -> TextAlign.Center
            MdAlign.End -> TextAlign.End
        },
    )
    Box(
        Modifier
            .widthIn(min = 96.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        InlineText(inlines, style, {}, {})
    }
}

// ── 公式 ──

@Composable
private fun MathView(latex: String) {
    val colors = LocalChatColors.current
    val density = LocalDensity.current
    val fontPx = with(density) { 17.sp.toPx() }

    var bitmap by remember(latex, fontPx) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(latex, fontPx) {
        val rendered = withContext(Dispatchers.Default) {
            LatexRenderer.render(latex, fontPx, colors.chatBodyText.toArgb())
        }
        // 位图必须按设备密度标注，否则在 3x 屏上会显示成三分之一大小
        rendered?.density = (density.density * 160).toInt()
        bitmap = rendered
    }

    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
    } else {
        // 公式未闭合或语法非法：回退为原文，保证信息不丢失
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(ChatDimens.radiusSm))
                .background(colors.markdownCodeBlock)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            BasicText(
                text = latex,
                style = TextStyle(
                    color = colors.chatBodyText,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    fontFamily = FontFamily.Monospace,
                ),
            )
        }
    }
}
