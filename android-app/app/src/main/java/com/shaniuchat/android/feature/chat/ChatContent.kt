package com.shaniuchat.android.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.domain.markdown.MarkdownParser
import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.Message
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.ReplyStatus
import com.shaniuchat.android.domain.model.UserMessage
import com.shaniuchat.android.feature.chat.markdown.MarkdownView

/**
 * 对话内容区。
 *
 * P4 起正文改用 Markdown 渲染（自绘，不引组件库），并按官方实测调整：
 * - 用户消息是左对齐纯文本，无气泡底色
 * - 助手消息下方是图标操作栏（复制 / 点赞 / 点踩 / 朗读 / 分享），右端独立的重新生成
 */
@Composable
fun ChatContent(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier,
    onCopyText: (String) -> Unit = {},
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val messages = viewModel.messages
    val listState = rememberLazyListState()

    // 流式过程中跟随到底部：末尾追加一个锚点 item，滚动到它即真正到底
    LaunchedEffect(messages.size, messages.lastOrNull()?.let { lastLength(it) }) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    Column(modifier.fillMaxSize()) {
        if (messages.isEmpty()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BasicText(
                    text = strings.welcomeMessageChat250808,
                    style = TextStyle(color = colors.labelSecondary, fontSize = 16.sp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(ChatDimens.spaceLg),
            ) {
                items(messages, key = { it.id }) { message ->
                    when (message) {
                        is UserMessage -> UserText(message)
                        is AssistantMessage -> AssistantReply(
                            message = message,
                            onRegenerate = { viewModel.regenerate(message.id) },
                            onCopyText = onCopyText,
                        )
                    }
                }
                // 底部锚点，用于把列表滚到真正的末尾
                item(key = "__bottom__") { Spacer(Modifier.height(1.dp)) }
            }
        }

        ComposerBar(
            value = viewModel.input,
            onValueChange = { viewModel.input = it },
            streaming = viewModel.streaming,
            thinking = viewModel.thinkingEnabled,
            search = viewModel.searchEnabled,
            onToggleThinking = { viewModel.thinkingEnabled = !viewModel.thinkingEnabled },
            onToggleSearch = { viewModel.searchEnabled = !viewModel.searchEnabled },
            onSend = viewModel::send,
            onStop = viewModel::stop,
        )
    }
}

private fun lastLength(message: Message): Int = when (message) {
    is AssistantMessage -> message.blocks.sumOf { block ->
        when (block) {
            is ReplyBlock.Text -> block.text.length
            is ReplyBlock.Thinking -> block.thinking.length
            else -> 0
        }
    }

    is UserMessage -> message.content.length
}

/** 用户消息：官方为左对齐纯文本，没有气泡底色 */
@Composable
private fun UserText(message: UserMessage) {
    val colors = LocalChatColors.current
    BasicText(
        text = message.content,
        modifier = Modifier.fillMaxWidth(),
        style = TextStyle(
            color = colors.chatBodyText,
            fontSize = 16.sp,
            lineHeight = 26.sp,
        ),
    )
}

@Composable
private fun AssistantReply(
    message: AssistantMessage,
    onRegenerate: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current

    Column(Modifier.fillMaxWidth()) {
        message.blocks.forEach { block ->
            when (block) {
                is ReplyBlock.Thinking -> {
                    if (block.thinking.isNotBlank()) {
                        val seconds = if (block.endedAt != null) {
                            ((block.endedAt - block.startedAt) / 1000).coerceAtLeast(1)
                        } else {
                            null
                        }
                        BasicText(
                            text = if (seconds == null) "正在思考…" else "已思考（用时 $seconds 秒）",
                            style = TextStyle(color = colors.labelTertiary, fontSize = 13.sp),
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }

                is ReplyBlock.Text -> {
                    if (block.text.isNotEmpty()) {
                        // 流式期间每 80ms 刷新一次，解析成本可接受
                        val blocks = remember(block.text) { MarkdownParser.parse(block.text) }
                        MarkdownView(
                            blocks = blocks,
                            onCopyCode = onCopyText,
                        )
                    }
                }

                is ReplyBlock.WebSearchResult, is ReplyBlock.WebFetchResult -> {
                    // P4.1 接入搜索过程卡片
                }

                is ReplyBlock.ServerToolUse -> Unit
            }
        }

        if (message.status == ReplyStatus.STREAMING) {
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = "…",
                style = TextStyle(color = colors.labelTertiary, fontSize = 16.sp),
            )
        }

        message.error?.let { error ->
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = error.message.ifBlank { strings.commonNetworkErrorToast },
                style = TextStyle(color = colors.stateErrorPrimary, fontSize = 13.sp),
            )
        }

        if (message.status == ReplyStatus.DONE || message.status == ReplyStatus.STOPPED) {
            Spacer(Modifier.height(12.dp))
            ReplyActionBar(
                onCopy = {
                    val text = message.blocks.filterIsInstance<ReplyBlock.Text>().joinToString("\n") { it.text }
                    if (text.isNotBlank()) onCopyText(text)
                },
                onRegenerate = onRegenerate,
            )
        }
    }
}

/** 助手消息下方的图标操作栏：复制 / 点赞 / 点踩 / 朗读 / 分享，右端独立的重新生成 */
@Composable
private fun ReplyActionBar(
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionIcon(OfficialIcons.Copy, "复制", onCopy)
        ActionIcon(OfficialIcons.Like, "赞", {})
        ActionIcon(OfficialIcons.Dislike, "踩", {})
        ActionIcon(OfficialIcons.Speaker, "朗读", {})
        ActionIcon(OfficialIcons.Share, "分享", {})
        Spacer(Modifier.weight(1f))
        ActionIcon(OfficialIcons.Refresh, "重新生成", onRegenerate)
    }
}

@Composable
private fun ActionIcon(
    vector: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    val colors = LocalChatColors.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        DsIcon(
            vector = vector,
            tint = colors.labelTertiary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ComposerBar(
    value: String,
    onValueChange: (String) -> Unit,
    streaming: Boolean,
    thinking: Boolean,
    search: Boolean,
    onToggleThinking: () -> Unit,
    onToggleSearch: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.inputMajor)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                BasicText(
                    text = strings.chatInputPlaceholder,
                    style = TextStyle(color = colors.labelTertiary, fontSize = 15.sp),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp, max = 120.dp),
                textStyle = TextStyle(color = colors.labelPrimary, fontSize = 15.sp, lineHeight = 22.sp),
                cursorBrush = SolidColor(colors.brandPrimary),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            TogglePill(text = "深度思考", active = thinking, onClick = onToggleThinking)
            Spacer(Modifier.width(8.dp))
            TogglePill(text = "智能搜索", active = search, onClick = onToggleSearch)
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (streaming || value.isNotBlank()) colors.brandPrimary else colors.interactiveBgHover)
                    .clickable(onClick = { if (streaming) onStop() else onSend() }),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = if (streaming) "■" else "↑",
                    style = TextStyle(
                        color = if (streaming || value.isNotBlank()) colors.labelPrimaryForeground else colors.labelTertiary,
                        fontSize = 14.sp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun TogglePill(text: String, active: Boolean, onClick: () -> Unit) {
    val colors = LocalChatColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(if (active) colors.buttonGhostActiveFill else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                color = if (active) colors.brandText else colors.labelSecondary,
                fontSize = 13.sp,
            ),
        )
    }
}
