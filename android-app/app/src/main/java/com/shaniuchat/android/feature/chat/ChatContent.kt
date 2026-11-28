package com.shaniuchat.android.feature.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shaniuchat.android.core.audio.AudioRecorder
import com.shaniuchat.android.core.audio.VoiceGesture
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.Strings
import com.shaniuchat.android.design.component.DsContextMenu
import com.shaniuchat.android.design.component.DsContextMenuItem
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.design.theme.LocalIsDarkTheme
import com.shaniuchat.android.domain.markdown.MarkdownParser
import com.shaniuchat.android.domain.markdown.MermaidRenderer
import coil.compose.AsyncImage
import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.Message
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.ReplyStatus
import com.shaniuchat.android.domain.model.SearchItem
import com.shaniuchat.android.domain.stream.ReplyAccumulator
import com.shaniuchat.android.domain.model.FileAttachmentRef
import com.shaniuchat.android.domain.model.UserMessage
import com.shaniuchat.android.feature.chat.markdown.MarkdownView
import com.shaniuchat.android.feature.chat.search.SearchSourcePill
import com.shaniuchat.android.feature.chat.search.SearchSourceSheet
import java.io.File
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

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
    onOpenUrl: (String) -> Unit = {},
    onShowToast: (String) -> Unit = {},
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val messages = viewModel.messages
    val listState = rememberLazyListState()
    val context = LocalContext.current

    // Mermaid 渲染器：内部持有一个离屏 WebView，随对话页销毁而释放
    val mermaidRenderer = remember { MermaidRenderer(context) }
    DisposableEffect(Unit) {
        onDispose { mermaidRenderer.release() }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri -> uri?.let { viewModel.attachFile(context, it) } }

    // 麦克风权限：首次进入语音模式时申请
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.toggleVoiceMode()
        } else {
            onShowToast(strings.voicePermissionDenied)
        }
    }

    // 来源面板：胶囊与引用角标都唤起它
    var sourceItems by remember { mutableStateOf<List<SearchItem>?>(null) }
    val allSources = remember(messages) {
        messages.flatMap { message ->
            (message as? AssistantMessage)
                ?.blocks
                ?.filterIsInstance<ReplyBlock.WebSearchResult>()
                ?.flatMap { it.items }
                ?: emptyList()
        }
    }

    // 用户消息长按菜单：锚定在长按位置的下方
    var userMenu by remember { mutableStateOf<UserMenuAnchor?>(null) }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val menuWidth = with(density) { 190.dp.toPx() }
    val menuHeight = with(density) { (44 * 3 + 12).dp.toPx() }

    // 长按位置取自根坐标系，而菜单挂在本容器下，需要扣掉本容器的原点
    var rootBounds by remember { mutableStateOf(Rect.Zero) }

    // 流式过程中跟随到底部：末尾追加一个锚点 item，滚动到它即真正到底
    LaunchedEffect(messages.size, messages.lastOrNull()?.let { lastLength(it) }) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    // 语音输入的一次性提示：本地渲染，不走全局 toast。
    // 提示的显示与消失拆成两个 effect：消费 notice 会改 key，
    // 若把延时放在同一个 effect 里，effect 会被取消导致提示永远不消失。
    var voiceToast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(viewModel.voiceNotice) {
        val notice = viewModel.voiceNotice ?: return@LaunchedEffect
        voiceToast = when (notice) {
            VoiceNotice.EMPTY -> strings.voiceInputEmpty
            VoiceNotice.FAILED -> strings.voiceInputFailed
            VoiceNotice.INTERRUPTED -> strings.voiceInputInterrupted
            VoiceNotice.NETWORK -> strings.voiceNetworkError
        }
        viewModel.consumeVoiceNotice()
    }
    LaunchedEffect(voiceToast) {
        if (voiceToast == null) return@LaunchedEffect
        delay(2400)
        voiceToast = null
    }

    // 「按住说话」区域的位置（根布局坐标系）。
    // 语音手势挂在根节点上——手指上滑后会离开按钮范围，
    // 若把手势挂在按钮自身的 pointerInput 上，节点会脱离命中路径导致手势中断。
    // 命中判定时要把根坐标换算到根节点的局部坐标，才能和 down.position 对齐。
    val voiceTalkBounds = remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { rootBounds = it.boundsInRoot() }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val areaRoot = voiceTalkBounds.value
                        if (!viewModel.voiceMode || areaRoot == null) continue
                        val area = areaRoot.translate(-rootBounds.left, -rootBounds.top)
                        if (!area.contains(down.position)) continue
                        down.consume()
                        var dy = 0f
                        viewModel.startVoiceRecording()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            dy += change.positionChange().y
                            viewModel.updateVoiceSwipe(dy / density.density)
                            change.consume()
                        }
                        viewModel.finishVoiceRecording(
                            dy / density.density <= -VoiceGesture.CANCEL_THRESHOLD_DP,
                        )
                    }
                }
            },
    ) {
        Column(modifier.fillMaxSize()) {
            if (messages.isEmpty()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // 撑满宽度并居中排版：字号放大后文字超出容器会被裁掉
                    BasicText(
                        text = strings.welcomeMessageChat250808,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        style = TextStyle(
                            color = colors.labelSecondary,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center,
                        ),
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
                            is UserMessage -> UserText(
                                message = message,
                                versions = viewModel.branchMap[message.parentId ?: ""]
                                    ?: emptyList(),
                                onSelectBranch = viewModel::selectBranch,
                                onLongClick = { bounds -> userMenu = UserMenuAnchor(message, bounds) },
                            )

                            is AssistantMessage -> AssistantReply(
                                message = message,
                                onRegenerate = { viewModel.regenerate(message.id) },
                                onCopyText = onCopyText,
                                onOpenSources = { sourceItems = it },
                                onCitationClick = { sourceItems = allSources },
                                reaction = viewModel.reactions[message.id] ?: 0,
                                speaking = viewModel.speakingMessageId == message.id,
                                onReact = viewModel::react,
                                onSpeak = viewModel::speak,
                                onShare = { shareText(context, ReplyAccumulator.textOf(it)) },
                                versions = viewModel.branchMap[message.parentId ?: ""] ?: emptyList(),
                                onSelectBranch = viewModel::selectBranch,
                                mermaidRenderer = mermaidRenderer,
                                canContinue = viewModel.messages.size > 0 &&
                                    viewModel.messages.lastOrNull()?.id == message.id &&
                                    ReplyAccumulator.canContinue(message),
                                onContinue = { viewModel.continueReply(message.id) },
                            )
                        }
                    }
                    // 底部锚点，用于把列表滚到真正的末尾
                    item(key = "__bottom__") { Spacer(Modifier.height(1.dp)) }
                }
            }

            sourceItems?.let { items ->
                SearchSourceSheet(
                    title = strings.sourceTitle,
                    items = items,
                    onDismiss = { sourceItems = null },
                    onOpen = { item ->
                        sourceItems = null
                        onOpenUrl(item.url)
                    },
                )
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
                onUpload = { filePicker.launch("*/*") },
                draftFiles = viewModel.draftFiles,
                onRemoveFile = viewModel::removeDraftFile,
                editing = viewModel.editTarget != null,
                onCancelEdit = viewModel::cancelEdit,
                voiceMode = viewModel.voiceMode,
                onToggleVoiceMode = {
                    if (viewModel.voiceMode) {
                        viewModel.toggleVoiceMode()
                    } else if (
                        ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.RECORD_AUDIO,
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        viewModel.toggleVoiceMode()
                    } else {
                        micPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                    }
                },
                onTalkBoundsChange = { voiceTalkBounds.value = it },
            )
        }

        // 语音提示气泡：官方是屏幕居中的灰色气泡
        voiceToast?.let { text ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.toastBg)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    BasicText(
                        text = text,
                        style = TextStyle(color = colors.labelPrimaryForeground, fontSize = 13.sp),
                    )
                }
            }
        }

        userMenu?.let { anchor ->
            // 遮罩吃掉点击，避免菜单外的点击穿透到消息列表
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { userMenu = null },
                    ),
            )
            DsContextMenu(
                items = buildList {
                    add(
                        DsContextMenuItem(
                            label = strings.copy,
                            icon = OfficialIcons.Copy,
                        ) {
                            userMenu = null
                            onCopyText(anchor.message.content)
                        },
                    )
                    add(
                        DsContextMenuItem(
                            label = strings.messagePressEdit,
                            icon = OfficialIcons.Edit,
                        ) {
                            userMenu = null
                            viewModel.startEdit(anchor.message, EditMode.REPLACE)
                        },
                    )
                    add(
                        DsContextMenuItem(
                            label = strings.messagePressEditToBranch,
                            icon = OfficialIcons.Branch,
                        ) {
                            userMenu = null
                            viewModel.startEdit(anchor.message, EditMode.BRANCH)
                        },
                    )
                },
                modifier = Modifier.offset {
                    // 官方：右边缘与消息右边缘对齐；下方空间不足时改为向上弹出
                    val originX = rootBounds.left
                    val originY = rootBounds.top
                    val screenHeight = with(density) { configuration.screenHeightDp.dp.toPx() } - originY
                    val below = anchor.bounds.bottom + 4.dp.toPx() - originY
                    val y = if (below + menuHeight > screenHeight) {
                        (anchor.bounds.top - menuHeight - 4.dp.toPx() - originY).coerceAtLeast(0f)
                    } else {
                        below
                    }
                    IntOffset(
                        x = (anchor.bounds.right - menuWidth - originX).roundToInt().coerceAtLeast(0),
                        y = y.roundToInt(),
                    )
                },
            )
        }
    }
}

/** 长按菜单的锚点：目标消息 + 它在根坐标系里的位置 */
private data class UserMenuAnchor(val message: UserMessage, val bounds: Rect)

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

/**
 * 用户消息：官方为左对齐纯文本，没有气泡底色。
 *
 * 长按弹出操作菜单（复制 / 修改 / 修改并创建分支），
 * 官方 App 的编辑不是就地展开，而是把正文搬进底部输入框。
 */
/**
 * 用户消息里的附件。
 *
 * 官方（chat-demo 同源）形态：图片显示正方形缩略图，纯图片时 120dp，
 * 与文档混排时缩到 64dp；非图片显示文件卡片（图标 + 文件名 + 大小）。
 */
@Composable
private fun MessageAttachments(
    files: List<FileAttachmentRef>,
    filesDir: File,
) {
    val colors = LocalChatColors.current
    val hasDocument = files.any { !it.isImage }
    val thumbSize = if (hasDocument) 64.dp else 120.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.Bottom,
    ) {
        files.forEach { file ->
            if (file.isImage) {
                val local = file.localPath?.let { File(filesDir, it) }
                if (local != null && local.isFile) {
                    AsyncImage(
                        model = local,
                        contentDescription = file.name,
                        modifier = Modifier
                            .size(thumbSize)
                            .clip(RoundedCornerShape(ChatDimens.radiusSm)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(thumbSize)
                            .clip(RoundedCornerShape(ChatDimens.radiusSm))
                            .background(colors.bgLayer3),
                        contentAlignment = Alignment.Center,
                    ) {
                        DsIcon(
                            vector = OfficialIcons.Photo,
                            tint = colors.labelTertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
                AttachmentFileCard(file = file)
            }
        }
    }
}

/** 非图片附件的卡片：图标 + 文件名 + 大小 */
@Composable
private fun AttachmentFileCard(file: FileAttachmentRef) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier
            .widthIn(max = 220.dp)
            .clip(RoundedCornerShape(ChatDimens.radiusSm))
            .background(colors.bgLayer3)
            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIcon(
            vector = OfficialIcons.Paperclip,
            tint = colors.labelSecondary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            BasicText(
                text = file.name,
                style = TextStyle(color = colors.chatBodyText, fontSize = 13.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (file.size > 0) {
                BasicText(
                    text = formatSize(file.size),
                    style = TextStyle(color = colors.labelTertiary, fontSize = 11.sp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserText(
    message: UserMessage,
    versions: List<String>,
    onSelectBranch: (String?, String) -> Unit,
    onLongClick: (Rect) -> Unit,
) {
    val colors = LocalChatColors.current
    var bounds by remember { mutableStateOf(Rect.Zero) }

    val context = LocalContext.current

    Column(Modifier.fillMaxWidth()) {
        if (message.files.isNotEmpty()) {
            MessageAttachments(
                files = message.files,
                filesDir = context.filesDir,
            )
            Spacer(Modifier.height(10.dp))
        }

        BasicText(
            text = message.content,
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onLongClick = { onLongClick(bounds) },
                ),
            style = TextStyle(
                color = colors.chatBodyText,
                fontSize = 16.sp,
                lineHeight = 26.sp,
            ),
        )

        if (versions.size > 1) {
            Spacer(Modifier.height(10.dp))
            BranchSwitcher(
                index = versions.indexOf(message.id).coerceAtLeast(0),
                total = versions.size,
                onPrev = {
                    val i = versions.indexOf(message.id)
                    if (i > 0) onSelectBranch(message.parentId, versions[i - 1])
                },
                onNext = {
                    val i = versions.indexOf(message.id)
                    if (i in 0 until versions.size - 1) {
                        onSelectBranch(message.parentId, versions[i + 1])
                    }
                },
            )
        }
    }
}

@Composable
private fun AssistantReply(
    message: AssistantMessage,
    onRegenerate: () -> Unit,
    onCopyText: (String) -> Unit,
    onOpenSources: (List<SearchItem>) -> Unit,
    onCitationClick: () -> Unit,
    reaction: Int,
    speaking: Boolean,
    versions: List<String>,
    onReact: (String, Int) -> Unit,
    onSpeak: (AssistantMessage) -> Unit,
    onShare: (AssistantMessage) -> Unit,
    onSelectBranch: (String?, String) -> Unit,
    mermaidRenderer: MermaidRenderer? = null,
    canContinue: Boolean = false,
    onContinue: () -> Unit = {},
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current

    val searchItems = remember(message) {
        message.blocks.filterIsInstance<ReplyBlock.WebSearchResult>().flatMap { it.items }
    }

    // 服务端会把同一段正文**分块下发**（块尾往往停在引用角标等事件处）。
    // 若逐块独立解析 Markdown，块尾的「。」之类会被当成独立段落单独成行，
    // 因此先把连续的文本块合并，再整体作为一份 Markdown 渲染。
    val units = remember(message) {
        val result = mutableListOf<Any>()
        val buffer = StringBuilder()
        message.blocks.forEach { block ->
            if (block is ReplyBlock.Text) {
                buffer.append(block.text)
            } else {
                if (buffer.isNotEmpty()) {
                    result.add(buffer.toString())
                    buffer.clear()
                }
                result.add(block)
            }
        }
        if (buffer.isNotEmpty()) result.add(buffer.toString())
        result
    }

    Column(Modifier.fillMaxWidth()) {
        units.forEach { unit ->
            when (unit) {
                is ReplyBlock.Thinking -> {
                    if (unit.thinking.isNotBlank()) {
                        ThinkingFold(
                            text = unit.thinking,
                            seconds = if (unit.endedAt != null) {
                                ((unit.endedAt - unit.startedAt) / 1000).coerceAtLeast(1)
                            } else {
                                null
                            },
                            strings = strings,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }

                is String -> {
                    if (unit.isNotEmpty()) {
                        // 流式期间每 80ms 刷新一次，解析成本可接受
                        val blocks = remember(unit) { MarkdownParser.parse(unit) }
                        MarkdownView(
                            blocks = blocks,
                            onCopyCode = onCopyText,
                            onCitationClick = { onCitationClick() },
                            mermaidRenderer = mermaidRenderer,
                            dark = LocalIsDarkTheme.current,
                            loading = message.status == ReplyStatus.STREAMING,
                        )
                    }
                }

                // 来源胶囊统一贴在回复末尾（官方形态），不在此处渲染
                else -> Unit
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

        if (searchItems.isNotEmpty() &&
            (message.status == ReplyStatus.DONE || message.status == ReplyStatus.STOPPED)
        ) {
            Spacer(Modifier.height(12.dp))
            SearchSourcePill(
                count = searchItems.size,
                iconUrls = searchItems.mapNotNull { it.siteIcon },
                label = "${searchItems.size} ${strings.sourceWebPages}",
                onClick = { onOpenSources(searchItems) },
            )
        }

        if (versions.size > 1) {
            Spacer(Modifier.height(10.dp))
            BranchSwitcher(
                index = versions.indexOf(message.id).coerceAtLeast(0),
                total = versions.size,
                onPrev = {
                    val i = versions.indexOf(message.id)
                    if (i > 0) onSelectBranch(message.parentId, versions[i - 1])
                },
                onNext = {
                    val i = versions.indexOf(message.id)
                    if (i in 0 until versions.size - 1) {
                        onSelectBranch(message.parentId, versions[i + 1])
                    }
                },
            )
        }

        if (message.status == ReplyStatus.DONE || message.status == ReplyStatus.STOPPED) {
            Spacer(Modifier.height(12.dp))
            ReplyActionBar(
                reaction = reaction,
                speaking = speaking,
                onCopy = {
                    val text = ReplyAccumulator.textOf(message)
                    if (text.isNotBlank()) {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                        onCopyText(text)
                    }
                },
                onLike = { onReact(message.id, 1) },
                onDislike = { onReact(message.id, -1) },
                onSpeak = { onSpeak(message) },
                onShare = { onShare(message) },
                onRegenerate = onRegenerate,
                canContinue = canContinue,
                onContinue = onContinue,
            )
        }
    }
}

/** 助手消息下方的图标操作栏：复制 / 点赞 / 点踩 / 朗读 / 分享，右端独立的重新生成 */
@Composable
private fun ReplyActionBar(
    reaction: Int,
    speaking: Boolean,
    onCopy: () -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onSpeak: () -> Unit,
    onShare: () -> Unit,
    onRegenerate: () -> Unit,
    canContinue: Boolean = false,
    onContinue: () -> Unit = {},
) {
    val colors = LocalChatColors.current
    val accent = colors.brandText
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionIcon(OfficialIcons.Copy, colors.labelTertiary, onCopy)
        ActionIcon(
            if (reaction > 0) OfficialIcons.LikeFill else OfficialIcons.Like,
            if (reaction > 0) accent else colors.labelTertiary,
            onLike,
        )
        ActionIcon(
            if (reaction < 0) OfficialIcons.DislikeFill else OfficialIcons.Dislike,
            if (reaction < 0) accent else colors.labelTertiary,
            onDislike,
        )
        ActionIcon(
            if (speaking) OfficialIcons.Stop else OfficialIcons.Speaker,
            if (speaking) accent else colors.labelTertiary,
            onSpeak,
        )
        ActionIcon(OfficialIcons.Share, colors.labelTertiary, onShare)
        Spacer(Modifier.weight(1f))
        if (canContinue) {
            ContinueButton(onContinue)
            Spacer(Modifier.width(8.dp))
        }
        ActionIcon(OfficialIcons.Refresh, colors.labelTertiary, onRegenerate)
    }
}

/** 「继续生成」文字按钮：回复被长度上限截断时可续写 */
@Composable
private fun ContinueButton(onClick: () -> Unit) {
    val colors = LocalChatColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .border(1.dp, colors.borderL2, RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        BasicText(
            text = LocalStrings.current.messageContinue,
            style = TextStyle(color = colors.labelPrimary, fontSize = 13.sp),
        )
    }
}

@Composable
private fun ActionIcon(
    vector: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        DsIcon(
            vector = vector,
            tint = tint,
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
    onUpload: () -> Unit,
    draftFiles: List<DraftFile>,
    onRemoveFile: (String) -> Unit,
    editing: Boolean = false,
    onCancelEdit: () -> Unit = {},
    voiceMode: Boolean = false,
    onToggleVoiceMode: () -> Unit = {},
    onTalkBoundsChange: (Rect?) -> Unit = {},
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.composerFill)
                .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
        ) {
            if (editing) {
                EditingTip(onCancel = onCancelEdit)
                Spacer(Modifier.height(8.dp))
            }

            if (draftFiles.isNotEmpty()) {
                DraftFilesRow(draftFiles = draftFiles, onRemove = onRemoveFile)
                Spacer(Modifier.height(8.dp))
            }

            // 输入行。语音模式下整行变成「按住说话」，与官方一致：
            // 官方不是在输入框下方另起一行，而是把输入框本身换成居中的提示文字。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onTalkBoundsChange(it.boundsInRoot()) },
                contentAlignment = Alignment.Center,
            ) {
                if (voiceMode) {
                    BasicText(
                        text = strings.voiceInputButton,
                        style = TextStyle(color = colors.chatBodyText, fontSize = 16.sp),
                    )
                } else {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            BasicText(
                                text = strings.chatInputPlaceholder,
                                style = TextStyle(color = colors.labelTertiary, fontSize = 16.sp),
                            )
                        }
                        BasicTextField(
                            value = value,
                            onValueChange = onValueChange,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp, max = 120.dp),
                            textStyle = TextStyle(
                                color = colors.chatBodyText,
                                fontSize = 16.sp,
                                lineHeight = 24.sp,
                            ),
                            cursorBrush = SolidColor(colors.brandPrimary),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                TogglePill(
                    icon = OfficialIcons.Think,
                    text = strings.deepThinking,
                    active = thinking,
                    onClick = onToggleThinking,
                )
                Spacer(Modifier.width(8.dp))
                TogglePill(
                    icon = OfficialIcons.Globe,
                    text = strings.smartSearch,
                    active = search,
                    onClick = onToggleSearch,
                )
                Spacer(Modifier.weight(1f))
                ComposerIconButton(
                    vector = OfficialIcons.Plus,
                    onClick = onUpload,
                    contentDescription = strings.uploadFile,
                )
                Spacer(Modifier.width(6.dp))
                if (voiceMode) {
                    // 语音模式下始终保留「切换至文字」，否则无法退出语音模式
                    ComposerIconButton(
                        vector = OfficialIcons.Keyboard,
                        onClick = onToggleVoiceMode,
                        contentDescription = strings.switchToText,
                    )
                    if (streaming || value.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        ComposerIconButton(
                            vector = if (streaming) OfficialIcons.Stop else OfficialIcons.Send,
                            onClick = { if (streaming) onStop() else onSend() },
                            filled = true,
                        )
                    }
                } else if (streaming || value.isNotBlank()) {
                    ComposerIconButton(
                        vector = if (streaming) OfficialIcons.Stop else OfficialIcons.Send,
                        onClick = { if (streaming) onStop() else onSend() },
                        filled = true,
                    )
                } else {
                    // 空输入时是「切换至语音」
                    ComposerIconButton(
                        vector = OfficialIcons.Speaker,
                        onClick = onToggleVoiceMode,
                        contentDescription = strings.switchToVoice,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        BasicText(
            text = strings.aiDisclaimer,
            style = TextStyle(color = colors.labelCaption, fontSize = 12.sp),
        )
    }
}

/**
 * 编辑态提示条。
 *
 * 官方 App 把提问正文搬进输入框改写时，输入框顶部会浮出一条提示并可取消。
 */
@Composable
private fun EditingTip(onCancel: () -> Unit) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIcon(
            vector = OfficialIcons.Edit,
            tint = colors.labelTertiary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        BasicText(
            text = strings.editingHint,
            style = TextStyle(color = colors.labelTertiary, fontSize = 13.sp),
        )
        Spacer(Modifier.weight(1f))
        BasicText(
            text = strings.cancel,
            style = TextStyle(color = colors.brandText, fontSize = 13.sp),
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .clickable(onClick = onCancel)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** 输入区右侧的圆形图标按钮 */
@Composable
private fun ComposerIconButton(
    vector: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    filled: Boolean = false,
    contentDescription: String? = null,
) {
    val colors = LocalChatColors.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (filled) colors.brandPrimary else Color.Transparent)
            .then(
                if (filled) Modifier
                else Modifier.border(1.dp, colors.labelSecondary, CircleShape),
            )
            .clickable(onClick = onClick)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        DsIcon(
            vector = vector,
            tint = if (filled) colors.labelPrimaryForeground else colors.chatBodyText,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun TogglePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalChatColors.current
    val tint = colors.brandText
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(if (active) colors.buttonGhostActiveFill else colors.chipFill)
            .border(1.dp, colors.brandText.copy(alpha = 0.30f), RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIcon(vector = icon, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        BasicText(
            text = text,
            style = TextStyle(color = tint, fontSize = 13.sp),
        )
    }
}

/** 用系统分享面板分享文本 */
private fun shareText(context: android.content.Context, text: String) {
    if (text.isBlank()) return
    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(
            android.content.Intent.createChooser(intent, null)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/**
 * 思考折叠。
 *
 * 官方文案「已思考（用时 N 秒）」，可展开查看完整思考过程。
 * 展开时以次要色渲染思考内容，与正文区分。
 */
@Composable
private fun ThinkingFold(
    text: String,
    seconds: Long?,
    strings: Strings,
) {
    val colors = LocalChatColors.current
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(ChatDimens.radiusXs))
            .clickable { expanded = !expanded }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIcon(
            vector = if (expanded) OfficialIcons.ChevronDown else OfficialIcons.ChevronRight,
            tint = colors.labelTertiary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        BasicText(
            text = if (seconds == null) {
                strings.thinkingNow
            } else {
                strings.thinkDuration.replace("{count}", seconds.toString())
            },
            style = TextStyle(color = colors.labelTertiary, fontSize = 13.sp),
        )
    }

    if (expanded) {
        val blocks = remember(text) { MarkdownParser.parse(text) }
        Box(Modifier.padding(start = 18.dp, top = 6.dp)) {
            MarkdownView(
                blocks = blocks,
                textColor = colors.labelTertiary,
                textSize = 14.sp,
            )
        }
    }
}

/** 分支切换器：‹ 1 / 3 ›，用于在同一提问下切换重新生成的版本 */
@Composable
private fun BranchSwitcher(
    index: Int,
    total: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = LocalChatColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .clickable(enabled = index > 0, onClick = onPrev),
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.ChevronLeft,
                tint = if (index > 0) colors.labelSecondary else colors.labelDimmed,
                modifier = Modifier.size(14.dp),
            )
        }
        BasicText(
            text = "${index + 1} / $total",
            style = TextStyle(color = colors.labelSecondary, fontSize = 13.sp),
        )
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .clickable(enabled = index < total - 1, onClick = onNext),
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.ChevronRight,
                tint = if (index < total - 1) colors.labelSecondary else colors.labelDimmed,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** 输入区上方的待发送附件卡片 */
@Composable
private fun DraftFilesRow(
    draftFiles: List<DraftFile>,
    onRemove: (String) -> Unit,
) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        draftFiles.forEach { file ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(ChatDimens.radiusSm))
                    .background(colors.bgLayer3)
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (file.error != null) colors.stateErrorPrimary else colors.brandText),
                    contentAlignment = Alignment.Center,
                ) {
                    DsIcon(
                        vector = if (file.isImage) OfficialIcons.Photo else OfficialIcons.Paperclip,
                        tint = colors.labelPrimaryForeground,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.widthIn(max = 140.dp)) {
                    BasicText(
                        text = file.name,
                        style = TextStyle(color = colors.chatBodyText, fontSize = 13.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    BasicText(
                        text = when {
                            file.error != null -> strings_error(file.error)
                            file.uploading -> "上传中…"
                            file.serverId != null -> formatSize(file.size)
                            else -> ""
                        },
                        style = TextStyle(
                            color = if (file.error != null) colors.stateErrorPrimary else colors.labelTertiary,
                            fontSize = 11.sp,
                        ),
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onRemove(file.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    DsIcon(
                        vector = OfficialIcons.Close,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

private fun strings_error(code: String): String = when (code) {
    "too_large" -> "文件超过 64 MiB"
    "no_api_key" -> "请先设置 API Key"
    else -> "上传失败"
}

private fun formatSize(size: Long): String = when {
    size >= 1024 * 1024 -> "${size / 1024 / 1024} MiB"
    size >= 1024 -> "${size / 1024} KiB"
    else -> "$size B"
}
