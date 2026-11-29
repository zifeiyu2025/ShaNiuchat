package com.shaniuchat.android.feature.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.shaniuchat.android.domain.model.Usage
import com.shaniuchat.android.domain.stream.ReplyAccumulator
import com.shaniuchat.android.domain.model.FileAttachmentRef
import com.shaniuchat.android.domain.model.UserMessage
import com.shaniuchat.android.feature.chat.markdown.MarkdownView
import com.shaniuchat.android.feature.chat.search.SearchSourcePill
import com.shaniuchat.android.feature.chat.search.SearchSourceSheet
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * 对话内容区。
 *
 * P4 起正文改用 Markdown 渲染（自绘，不引组件库），并按官方实测调整：
 * - 用户消息是**右对齐气泡**（2026-11 真机实测修正，详见 UserText 注释）
 * - 助手消息下方是图标操作栏（复制 / 点赞 / 点踩 / 朗读 / 分享），右端独立的重新生成；
 *   官方只在最后一条回复上显示操作栏
 */
@Composable
fun ChatContent(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier,
    onCopyText: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onShowToast: (String) -> Unit = {},
    /**
     * 主页欢迎态的 hero 内容（鲸鱼 + 欢迎语）。
     * 传入且没有消息时显示它替代灰色提示——官方主页即新对话，底部始终有输入区。
     */
    hero: (@Composable () -> Unit)? = null,
    /**
     * 接管发送：欢迎态首条发送要先隐式建会话；默认 viewModel.send()。
     */
    onSend: (() -> Unit)? = null,
    /**
     * 输入框位置（根坐标系）上报：由外层统一处理「点击别处收起键盘」，
     * 落在输入区内的点击不处理，避免点输入框时刚聚焦就被清掉。
     */
    onInputAreaChange: (Rect?) -> Unit = {},
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val messages = viewModel.messages
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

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

    // 本轮用量面板（操作栏「本轮用量」图标唤起）
    var usageMessage by remember { mutableStateOf<AssistantMessage?>(null) }

    // 用户消息长按菜单：锚定在长按位置的下方
    var userMenu by remember { mutableStateOf<UserMenuAnchor?>(null) }

    // AI 回复长按菜单（官方：复制/选择文本/重新生成/喜欢/不喜欢/朗读/分享/本轮用量）
    var assistantMenu by remember { mutableStateOf<AssistantMenuAnchor?>(null) }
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
                    voiceLoop@ while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val areaRoot = voiceTalkBounds.value
                        if (!viewModel.voiceMode || areaRoot == null) continue
                        val area = areaRoot.translate(-rootBounds.left, -rootBounds.top)
                        if (!area.contains(down.position)) continue
                        down.consume()
                        var dy = 0f
                        // Compose 1.7 没有 PointerEventType.Cancel：来电/通知手势等系统取消会
                        // 取消 pointerInput 协程，或让手指 id 从事件流里消失；两种都按取消处理。
                        var interrupted = false
                        viewModel.startVoiceRecording()
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    interrupted = true
                                    break
                                }
                                if (!change.pressed) break
                                dy += change.positionChange().y
                                viewModel.updateVoiceSwipe(dy / density.density)
                                change.consume()
                            }
                        } catch (_: CancellationException) {
                            interrupted = true
                        }
                        viewModel.finishVoiceRecording(
                            cancel = interrupted ||
                                dy / density.density <= -VoiceGesture.CANCEL_THRESHOLD_DP,
                        )
                        if (interrupted) break@voiceLoop
                    }
                }
            }
    ) {
        Column(modifier.fillMaxSize()) {
            if (messages.isEmpty()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (hero != null) {
                        hero()
                    } else {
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
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                    // 官方实测：文字列左右留白 20dp（AI 正文左缘 22dp≈20dp+字形边距），
                    // 首条消息距顶栏 20dp；用户气泡自身再带 10dp 呼吸空间
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
                    // 官方消息项间隙 12dp（思考行自带 10dp 垂直内边距，回复列再补 10dp 底部）
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 官方编辑态：除正在编辑的那条消息外，其余消息按 0.16 不透明度压暗
                    // （背景不压暗、顶栏不压暗），点被压暗的消息即取消编辑
                    val editingMessageId = viewModel.editTarget?.messageId
                    items(messages, key = { it.id }) { message ->
                        val dimmed = editingMessageId != null && message.id != editingMessageId
                        val msgAlpha by animateFloatAsState(
                            targetValue = if (dimmed) 0.16f else 1f,
                            animationSpec = tween(180),
                            label = "editDim",
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .alpha(msgAlpha)
                                .then(
                                    if (dimmed) {
                                        Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { viewModel.cancelEdit() },
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            when (message) {
                                is UserMessage -> UserText(
                                    message = message,
                                    versions = viewModel.branchMap[message.parentId ?: ""]
                                        ?: emptyList(),
                                    onSelectBranch = viewModel::selectBranch,
                                    onEditClick = {
                                        // 编辑中点击别的气泡 = 放弃当前编辑，不切换编辑目标
                                        if (viewModel.editTarget != null) {
                                            viewModel.cancelEdit()
                                        } else if (!viewModel.streaming) {
                                            viewModel.startEdit(message, EditMode.REPLACE)
                                        }
                                    },
                                    onLongClick = { bounds ->
                                        if (viewModel.editTarget != null) {
                                            viewModel.cancelEdit()
                                        } else {
                                            userMenu = UserMenuAnchor(message, bounds)
                                        }
                                    },
                                )

                                is AssistantMessage -> AssistantReply(
                                    message = message,
                                    isLast = message.id == messages.lastOrNull()?.id,
                                    onRegenerate = { viewModel.regenerate(message.id) },
                                    onCopyText = onCopyText,
                                    onOpenSources = { sourceItems = it },
                                    onCitationClick = { sourceItems = allSources },
                                    speaking = viewModel.speakingMessageId == message.id,
                                    onSpeak = viewModel::speak,
                                    onOpenUsage = { usageMessage = message },
                                    onLongClick = { press ->
                                        assistantMenu = AssistantMenuAnchor(message, press)
                                    },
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
                    }
                    // 底部锚点，用于把列表滚到真正的末尾
                    item(key = "__bottom__") { Spacer(Modifier.height(1.dp)) }
                }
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

            usageMessage?.let { message ->
                UsageSheet(
                    usage = message.usage,
                    onDismiss = { usageMessage = null },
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
                // 发送 / 取消编辑后收起键盘（官方行为：离开输入状态键盘不残留）
                onSend = {
                    keyboard?.hide()
                    (onSend ?: viewModel::send)()
                },
                onStop = viewModel::stop,
                onUpload = { filePicker.launch("*/*") },
                draftFiles = viewModel.draftFiles,
                onRemoveFile = viewModel::removeDraftFile,
                editing = viewModel.editTarget != null,
                onCancelEdit = {
                    keyboard?.hide()
                    viewModel.cancelEdit()
                },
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
                onInputBoundsChange = onInputAreaChange,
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

        assistantMenu?.let { anchor ->
            val message = anchor.message
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { assistantMenu = null },
                    ),
            )
            DsContextMenu(
                items = buildList {
                    add(
                        DsContextMenuItem(
                            label = strings.copy,
                            icon = OfficialIcons.Copy,
                        ) {
                            assistantMenu = null
                            val text = ReplyAccumulator.textOf(message)
                            if (text.isNotBlank()) onCopyText(text)
                        },
                    )
                    // 官方菜单还有「选择文本」，需要整套文本选择模式，暂未实现
                    add(
                        DsContextMenuItem(
                            label = strings.regenerate,
                            icon = OfficialIcons.Refresh,
                        ) {
                            assistantMenu = null
                            viewModel.regenerate(message.id)
                        },
                    )
                    add(
                        DsContextMenuItem(
                            label = strings.readAloud,
                            icon = OfficialIcons.Speaker,
                        ) {
                            assistantMenu = null
                            viewModel.speak(message)
                        },
                    )
                    add(
                        DsContextMenuItem(
                            label = strings.messageUsage,
                            icon = OfficialIcons.Usage,
                        ) {
                            assistantMenu = null
                            usageMessage = message
                        },
                    )
                },
                modifier = Modifier.offset {
                    val originX = rootBounds.left
                    val originY = rootBounds.top
                    val screenWidth = with(density) { configuration.screenWidthDp.dp.toPx() }
                    val screenHeight = with(density) { configuration.screenHeightDp.dp.toPx() } - originY
                    val menuWidthPx = with(density) { 190.dp.toPx() }
                    val menuHeightPx = with(density) { (44 * 4 + 12).dp.toPx() }
                    val margin = with(density) { 8.dp.toPx() }
                    val gap = with(density) { 8.dp.toPx() }
                    // 以按下点为锚：横向菜单中心对着手指，纵向优先落在手指下方，放不下就翻到上方
                    val x = (anchor.press.x - originX - menuWidthPx / 2f)
                        .coerceIn(margin, (screenWidth - menuWidthPx - margin).coerceAtLeast(margin))
                    val below = anchor.press.y - originY + gap
                    val y = if (below + menuHeightPx + margin > screenHeight) {
                        (anchor.press.y - originY - menuHeightPx - gap).coerceAtLeast(margin)
                    } else {
                        below
                    }
                    IntOffset(x.roundToInt(), y.roundToInt())
                },
            )
        }
    }
}

/** 长按菜单的锚点：目标消息 + 它在根坐标系里的位置 */
private data class UserMenuAnchor(val message: UserMessage, val bounds: Rect)

/** AI 回复长按菜单的锚点：目标消息 + 按下位置（根坐标系） */
private data class AssistantMenuAnchor(val message: AssistantMessage, val press: Offset)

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
 * 用户消息：官方为**右对齐气泡**（这是 2026-11 真机实测修正——早期基线误记为左对齐纯文本）。
 *
 * 气泡实测（1156x2510 @480dpi，uiautomator bounds + 截图取色）：
 * - 底色 深色 #333333 / 浅色 #EDF3FE（demo 同款 Blue50），文字 labelPrimary，16sp/24sp 行高
 * - 内边距 竖 10dp、横 15dp；单行整高 44dp
 * - 圆角非对称：左上/右上/左下 17dp，**右下 4dp**（小圆角是「尾巴」角）
 * - 右缘距屏幕 15dp，比文字列（20dp）更贴边——整体右移 5dp 突破列内边距
 * - 最大宽 = 屏宽 - 82dp（385dp 屏上实测 304dp）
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
    onEditClick: () -> Unit,
    onLongClick: (Rect) -> Unit,
) {
    val colors = LocalChatColors.current
    var bounds by remember { mutableStateOf(Rect.Zero) }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
    ) {
        if (message.files.isNotEmpty()) {
            MessageAttachments(
                files = message.files,
                filesDir = context.filesDir,
            )
            Spacer(Modifier.height(8.dp))
        }

        // 官方气泡只有正文非空才渲染（纯附件消息没有气泡）
        if (message.content.isNotEmpty()) {
            BasicText(
                text = message.content,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentSize(Alignment.CenterEnd)
                    // 右移 5dp：官方气泡右距 15dp < 列内边距 20dp
                    .offset(x = 5.dp)
                    .widthIn(max = with(configuration) { screenWidthDp.dp - 82.dp })
                    .onGloballyPositioned { bounds = it.boundsInRoot() }
                    .clip(RoundedCornerShape(17.dp, 17.dp, 4.dp, 17.dp))
                    .background(colors.bubble)
                    .padding(horizontal = 15.dp, vertical = 10.dp)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        // 官方实测：单击气泡 = 进入「修改输入」编辑态（正文搬进输入框）
                        onClick = onEditClick,
                        onLongClick = { onLongClick(bounds) },
                    ),
                style = TextStyle(
                    color = colors.labelPrimary,
                    fontSize = 16.sp,
                    // 官方文本节点恰为 24dp 行盒（单行气泡整高 44dp）：
                    // 关闭 Compose 默认的行高裁剪才能得到同样的盒子
                    lineHeight = 24.sp,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None,
                    ),
                ),
            )
        }

        if (versions.size > 1) {
            // demo 样式：切换器紧贴气泡下方 6px，与气泡一起右对齐
            Spacer(Modifier.height(6.dp))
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AssistantReply(
    message: AssistantMessage,
    isLast: Boolean,
    onRegenerate: () -> Unit,
    onCopyText: (String) -> Unit,
    onOpenSources: (List<SearchItem>) -> Unit,
    onCitationClick: () -> Unit,
    speaking: Boolean,
    onSpeak: (AssistantMessage) -> Unit,
    onOpenUsage: () -> Unit,
    /** 长按位置（根坐标），菜单以它为锚点 */
    onLongClick: (Offset) -> Unit,
    versions: List<String>,
    onSelectBranch: (String?, String) -> Unit,
    mermaidRenderer: MermaidRenderer? = null,
    canContinue: Boolean = false,
    onContinue: () -> Unit = {},
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current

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

    val hasVisibleContent = remember(message) {
        units.any {
            when (it) {
                is String -> it.isNotBlank()
                is ReplyBlock.Thinking -> it.thinking.isNotBlank()
                else -> true
            }
        }
    }

    // 官方消息列的间距模型（uiautomator 实测）：列表 spacedBy 12dp +
    // 回复列自带 10dp 底部内边距 + 思考行自带 10dp 垂直内边距。
    // 视觉结果：气泡→思考文字 22dp、思考→正文 10dp、正文→下一条气泡 22dp。
    var cellBounds by remember { mutableStateOf(Rect.Zero) }
    Column(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { cellBounds = it.boundsInRoot() }
            // 官方实测：长按 AI 回复正文弹操作菜单（复制/选择文本/重新生成/喜欢/不喜欢/朗读/分享/本轮用量）。
            // 在 Initial 阶段“旁观”按下、不消费事件：正文里的链接、代码块复制、思考折叠照常可点，
            // 长按也不会被这些子节点吃掉（挂在 combinedClickable 上时，按到它们就弹不出菜单）。
            .pointerInput(Unit) {
                val timeout = viewConfiguration.longPressTimeoutMillis
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var canceled = false
                    val finished = withTimeoutOrNull(timeout) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed ||
                                (change.position - down.position).getDistance() > slop
                            ) {
                                canceled = true
                                return@withTimeoutOrNull Unit
                            }
                        }
                    }
                    if (finished != null || canceled) return@awaitEachGesture
                    // 长按成立：菜单锚定在按下的位置（根坐标），而不是整条消息的左下角
                    onLongClick(cellBounds.topLeft + down.position)
                    // 吞掉这次抬起，避免菜单弹出的同时把下面的链接/复制按钮也点了
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial)
                            .changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                    }
                }
            }
            .padding(bottom = 10.dp),
    ) {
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

        // 官方等待态是三个呼吸圆点，只在还没有任何可见内容时出现
        if (message.status == ReplyStatus.STREAMING && !hasVisibleContent) {
            WaitingDots()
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

        // 官方只在**最后一条**回复上显示操作栏（旧消息在手机上无 hover，完全隐藏），
        // 分支切换器与其同行放在最左（chat-demo 同构）；
        // 非最后消息若有多版本，切换器仍要可见（demo 中它不随 .actions 淡出）
        if (!isLast && versions.size > 1) {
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

        if (isLast && (message.status == ReplyStatus.DONE || message.status == ReplyStatus.STOPPED)) {
            Spacer(Modifier.height(12.dp))
            ReplyActionBar(
                messageId = message.id,
                parentId = message.parentId,
                speaking = speaking,
                usage = message.usage,
                versions = versions,
                onSelectBranch = onSelectBranch,
                onCopy = {
                    val text = ReplyAccumulator.textOf(message)
                    if (text.isNotBlank()) onCopyText(text)
                },
                onSpeak = { onSpeak(message) },
                onOpenUsage = onOpenUsage,
                onRegenerate = onRegenerate,
                canContinue = canContinue,
                onContinue = onContinue,
            )
        }
    }
}

/**
 * 助手消息下方的图标操作栏：复制 / 朗读 / 本轮用量，右端独立的重新生成。
 *
 * 按需求移除了官方的赞 / 踩 / 分享（功能保留在 ViewModel，仅无入口），
 * 加入官方「本轮用量」图标（ic_usage_outline_20，内容描述=本轮用量）。
 *
 * 官方实测：图标墨水 16dp、点击节拍 37dp；整条操作栏比文字列左移 6dp
 * （与 chat-demo `.bottom { left: -6px }` 同构，官方首图标中心 x=33dp vs 列左缘 20dp）。
 */
@Composable
private fun ReplyActionBar(
    messageId: String,
    parentId: String?,
    speaking: Boolean,
    usage: Usage?,
    versions: List<String>,
    onSelectBranch: (String?, String) -> Unit,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onOpenUsage: () -> Unit,
    onRegenerate: () -> Unit,
    canContinue: Boolean = false,
    onContinue: () -> Unit = {},
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val accent = colors.brandText
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .offset(x = (-6).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (versions.size > 1) {
            BranchSwitcher(
                index = versions.indexOf(messageId).coerceAtLeast(0),
                total = versions.size,
                onPrev = {
                    val i = versions.indexOf(messageId)
                    if (i > 0) onSelectBranch(parentId, versions[i - 1])
                },
                onNext = {
                    val i = versions.indexOf(messageId)
                    if (i in 0 until versions.size - 1) {
                        onSelectBranch(parentId, versions[i + 1])
                    }
                },
            )
            Spacer(Modifier.width(10.dp))
        }
        ActionIcon(OfficialIcons.Copy, colors.labelTertiary, onCopy)
        ActionIcon(
            if (speaking) OfficialIcons.Stop else OfficialIcons.Speaker,
            if (speaking) accent else colors.labelTertiary,
            onSpeak,
        )
        Box(
            modifier = Modifier
                .size(37.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenUsage)
                .semantics { contentDescription = strings.messageUsage },
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.Usage,
                tint = colors.labelTertiary,
                modifier = Modifier.size(24.dp),
            )
        }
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
            .size(37.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // 官方图标墨水 16dp：24dp 网格矢量渲染 24dp 时墨水恰为 16dp
        DsIcon(
            vector = vector,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** 官方等待态：三个呼吸圆点（chat-demo `.waiting` / `.waitingDot`：6dp 圆、6dp 间距） */
@Composable
private fun WaitingDots() {
    val colors = LocalChatColors.current
    val transition = rememberInfiniteTransition(label = "waiting")
    Row(
        modifier = Modifier
            .padding(top = 6.dp, bottom = 4.dp)
            .height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 450, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 150),
                ),
                label = "dot$index",
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(colors.labelDimmed),
            )
        }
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
    /** 输入框位置变化回调（根坐标系）：用于判断点击是否落在输入区 */
    onInputBoundsChange: (Rect?) -> Unit = {},
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    // 输入框状态。外部文本变化（载入编辑正文 / 恢复草稿 / 语音转写）时同步内容，
    // 并把光标放到末尾——官方进入编辑态时光标停在正文末尾。
    // 用 TextFieldState 而不是受控的 TextFieldValue，后者会吞掉输入法的拼音组合态。
    val textState = rememberTextFieldState(initialText = value)
    val clipboard = LocalClipboardManager.current
    val textToolbar = LocalTextToolbar.current
    // 输入框在根坐标系里的位置：系统文本工具条按根坐标定位
    var fieldRootBounds by remember { mutableStateOf(Rect.Zero) }
    val currentValue by rememberUpdatedState(value)
    LaunchedEffect(value, editing) {
        // 进入编辑态强制置光标到末尾；其余情况只在文本被外部改写时同步
        if (editing || textState.text.toString() != value) {
            textState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.collect { text ->
            if (text != currentValue) onValueChange(text)
        }
    }

    // 官方：进入编辑态即自动聚焦、弹出键盘，光标停在正文末尾
    LaunchedEffect(editing, voiceMode) {
        // 语音模式下输入框未参与组合，FocusRequester 无挂载点，不能调用
        if (voiceMode) return@LaunchedEffect
        if (editing) {
            focusRequester.requestFocus()
            keyboard?.show()
        } else {
            focusRequester.freeFocus()
        }
    }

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
                .background(colors.composerFill),
        ) {
            if (editing) {
                EditingTip(onCancel = onCancelEdit)
            }

            Column(
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = 10.dp,
                    top = if (editing) 12.dp else 14.dp,
                    bottom = 10.dp,
                ),
            ) {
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
                                state = textState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 24.dp, max = 120.dp)
                                    .focusRequester(focusRequester)
                                    .onGloballyPositioned {
                                        onInputBoundsChange(it.boundsInRoot())
                                        fieldRootBounds = it.boundsInRoot()
                                    }
                                    // 空输入框长按：Compose 自带长按不弹任何菜单（实测只有光标闪一下），
                                    // 这里补一个与系统一致的「粘贴」浮层；有文字时仍走输入框自带的复制/剪切。
                                    .pointerInput(Unit) {
                                        val timeout = viewConfiguration.longPressTimeoutMillis
                                        val slop = viewConfiguration.touchSlop
                                        awaitEachGesture {
                                            val down = awaitFirstDown(
                                                requireUnconsumed = false,
                                                pass = PointerEventPass.Initial,
                                            )
                                            if (textState.text.isNotEmpty()) return@awaitEachGesture
                                            var canceled = false
                                            val finished = withTimeoutOrNull(timeout) {
                                                while (true) {
                                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                    if (change == null || !change.pressed ||
                                                        (change.position - down.position).getDistance() > slop
                                                    ) {
                                                        canceled = true
                                                        return@withTimeoutOrNull Unit
                                                    }
                                                }
                                            }
                                            if (finished != null || canceled) return@awaitEachGesture
                                            val clip = clipboard.getText()?.text
                                            if (clip.isNullOrEmpty()) return@awaitEachGesture
                                            // 先聚焦并弹出输入法，再按输入框的**根坐标**弹系统工具条：
                                            // 系统工具条按根坐标定位，传窗口坐标会多出状态栏偏移，键盘一弹就乱跳
                                            focusRequester.requestFocus()
                                            keyboard?.show()
                                            textToolbar.showMenu(
                                                rect = fieldRootBounds,
                                                onCopyRequested = null,
                                                onPasteRequested = {
                                                    textState.edit { replace(0, 0, clip) }
                                                },
                                                onCutRequested = null,
                                                onSelectAllRequested = null,
                                            )
                                        }
                                    },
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

                Spacer(Modifier.height(12.dp))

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
                        // 官方「上传文件」是圆圈加号（ic_add_outline_26），不是裸加号
                        vector = OfficialIcons.Add,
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
        }

        // 官方编辑态不显示免责声明（键盘上方只有输入卡片）
        if (!editing) {
            Spacer(Modifier.height(8.dp))

            BasicText(
                text = strings.aiDisclaimer,
                style = TextStyle(color = colors.labelCaption, fontSize = 12.sp),
            )
        }
    }
}

/**
 * 编辑态标题条。
 *
 * 官方实测（official_edit.png 取色）：输入卡片顶部一条 42dp 的 #333333 标题条，
 * 「修改输入」14sp 左对齐；右端 28dp 圆形按钮（#3D3D3D）内是白色 ✕。
 * 标题条铺满卡片宽度，圆角由卡片裁剪。
 */
@Composable
private fun EditingTip(onCancel: () -> Unit) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(colors.composerHeaderFill)
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = strings.editInputTitle,
            style = TextStyle(color = colors.labelPrimary, fontSize = 14.sp),
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.composerHeaderButtonFill)
                .clickable(onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.Close,
                tint = colors.labelPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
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
            // 官方输入区按钮没有容器描边，圆圈由图标自身（ic_add_outline_26 / ic_voice_outline_26）提供
            modifier = Modifier.size(if (filled) 20.dp else 26.dp),
        )
    }
}

/**
 * Composer 开关胶囊（深度思考 / 智能搜索）。
 *
 * 官方实测（1156x2510 截图取色，pill 高 29dp）：
 * - **开启**：底 #2A3141、框 #364268、字与图标 #7298F7
 * - **关闭**：透明底（露出输入卡片 #242424）、灰框 #474849、字与图标白 #F8F8F8
 * 图标墨水 ~12dp，文字 13sp。
 */
@Composable
private fun TogglePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalChatColors.current
    val isDark = LocalIsDarkTheme.current
    val fill = if (active) colors.chipFill else Color.Transparent
    val border = if (active) {
        if (isDark) Color(0xFF364268) else colors.brandText.copy(alpha = 0.35f)
    } else {
        if (isDark) Color(0xFF474849) else Color(0xFFE1E5EE)
    }
    val content = if (active) colors.brandText else colors.labelPrimary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(fill)
            .border(1.dp, border, RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 12.dp)
            .heightIn(min = 29.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIcon(vector = icon, tint = content, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(5.dp))
        BasicText(
            text = text,
            style = TextStyle(color = content, fontSize = 13.sp),
        )
    }
}

/**
 * 思考折叠。
 *
 * 官方文案「已思考（用时 N 秒）」，可展开查看完整思考过程。
 * 行实测高 44dp：24dp 文字 + 上下各 10dp 内边距（点击区含内边距）。
 *
 * 展开态官方实测（截图取色）：整个思考块左侧有一条 **1.3dp 竖线（#242424）**，
 * 距列左缘 ~9dp；思考文字整体缩进到 ~44dp（比正文深 24dp），颜色 #B9BABB
 * （比正文暗、比次要灰亮），字号 14sp。
 */
@Composable
private fun ThinkingFold(
    text: String,
    seconds: Long?,
    strings: Strings,
) {
    val isDark = LocalIsDarkTheme.current
    // 官方实测思考灰：深 #B9BABB；浅色按同层灰推导（demo 用 label-secondary）
    val thinkingGrey = if (isDark) Color(0xFFB9BABB) else Color(0xFF61666B)
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(ChatDimens.radiusXs))
            .clickable { expanded = !expanded }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIcon(
            vector = if (expanded) OfficialIcons.ChevronDown else OfficialIcons.ChevronRight,
            tint = thinkingGrey,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        BasicText(
            text = if (seconds == null) {
                strings.thinkingNow
            } else {
                strings.thinkDuration.replace("{count}", seconds.toString())
            },
            style = TextStyle(color = thinkingGrey, fontSize = 13.sp),
        )
    }

    if (expanded) {
        val blocks = remember(text) { MarkdownParser.parse(text) }
        // 官方形态：左侧竖线贯穿整个思考块，文字整体缩进
        Row(Modifier.height(IntrinsicSize.Min).padding(start = 9.dp)) {
            Box(
                Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(if (isDark) Color(0xFF242424) else Color(0xFFEBEEF2)),
            )
            Spacer(Modifier.width(15.dp))
            MarkdownView(
                blocks = blocks,
                textColor = thinkingGrey,
                textSize = 14.sp,
            )
        }
    }
}

/**
 * 分支切换器（用户消息的修改次数 / 回复的重生成版本）：‹ 1 / 3 ›。
 *
 * demo 样式（BranchSwitcher.module.css）：高 28px、项间距 2px、
 * 数字 15px/18px w500 等宽数字（tabular-nums）、颜色 label-tertiary、箭头 14px。
 */
@Composable
private fun BranchSwitcher(
    index: Int,
    total: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier.height(28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = index > 0, onClick = onPrev),
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.ChevronLeft,
                tint = if (index > 0) colors.labelTertiary else colors.labelDimmed,
                modifier = Modifier.size(14.dp),
            )
        }
        BasicText(
            text = "${index + 1} / $total",
            style = TextStyle(
                color = colors.labelTertiary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = index < total - 1, onClick = onNext),
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.ChevronRight,
                tint = if (index < total - 1) colors.labelTertiary else colors.labelDimmed,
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

/**
 * 本轮用量面板（操作栏「本轮用量」图标唤起）。
 *
 * 官方形态（2026-11 真机取证）：底部面板 #1E1E1E，标题行 = 圆柱图标 + 「本轮消耗额度」
 * + 右侧大号金额；副标题「按「空闲时段」价格估算」；#292929 明细卡片分输入/输出两段
 * （单价/用量/金额，段间一条 #3C3C3D 分割线）；底部进度圈 + 「截止到本轮，上下文已占用 N%」。
 * 官方还有「免费」chip，那是官方 App 自带额度的状态，API Key 直连场景不适用，故省略。
 *
 * 金额口径：官方展示 输入 1 元 / 百万 tokens、输出 4 元 / 百万 tokens（空闲时段价），
 * 总额 = 缓存未命中×1‰ + 输出×4‰。缓存未命中 = 总输入 − 缓存读取。
 */
@Composable
private fun UsageSheet(
    usage: Usage?,
    onDismiss: () -> Unit,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val isDark = LocalIsDarkTheme.current
    val sheetBg = if (isDark) Color(0xFF1E1E1E) else colors.bgLayer2
    val cardBg = if (isDark) Color(0xFF292929) else Color(0xFFF5F5F5)
    val divider = if (isDark) Color(0xFF3C3C3D) else colors.borderL1

    val inTotal = usage?.inputTokens ?: 0
    val cacheRead = usage?.cacheReadInputTokens ?: 0
    val miss = (inTotal - cacheRead).coerceAtLeast(0)
    val out = usage?.outputTokens ?: 0
    val inPrice = 1f
    val outPrice = 4f
    val totalCost = miss / 1e6f * inPrice + out / 1e6f * outPrice
    val contextPct = ((inTotal + out) / 128_000f * 100).toInt()

    // 官方面板可下滑关闭（AnchoredDraggable）：下拉超过 1/4 屏高即关闭，否则弹回
    val dragY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .offset { IntOffset(0, dragY.value.roundToInt()) }
                    .clip(
                        RoundedCornerShape(
                            topStart = ChatDimens.radiusLg,
                            topEnd = ChatDimens.radiusLg,
                        ),
                    )
                    .background(sheetBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragY.value > 320f) {
                                    onDismiss()
                                } else {
                                    scope.launch { dragY.animateTo(0f) }
                                }
                            },
                            onDragCancel = {
                                scope.launch { dragY.animateTo(0f) }
                            },
                        ) { change, dragAmount ->
                            if (dragY.value + dragAmount > 0f) {
                                change.consume()
                                scope.launch { dragY.snapTo(dragY.value + dragAmount) }
                            }
                        }
                    }
                    .padding(top = 8.dp, start = 20.dp, end = 20.dp)
                    .padding(bottom = 48.dp),
            ) {
                // 顶部拖动条
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 18.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(colors.labelDimmed),
                )

                // 标题行：图标 + 标题 + 右侧金额
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DsIcon(
                        vector = OfficialIcons.Usage,
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    BasicText(
                        text = strings.usageSheetTitle,
                        style = TextStyle(color = colors.labelPrimary, fontSize = 16.sp),
                    )
                    Spacer(Modifier.weight(1f))
                    BasicText(
                        text = "${formatCost(totalCost)} 元",
                        style = TextStyle(
                            color = colors.labelPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
                BasicText(
                    text = strings.usageSheetHint,
                    modifier = Modifier.padding(top = 6.dp),
                    style = TextStyle(color = colors.labelTertiary, fontSize = 13.sp),
                )

                // 明细卡片：输入 / 输出 两段
                Column(
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                ) {
                    UsageRow(strings.usageInput, strings.usageUnitPrice, strings.usagePricePerMillion.replace("{price}", "1"))
                    UsageRow(strings.usageCacheMiss, strings.usageTokensLabel, "$miss tokens")
                    UsageRow("", strings.usageMoneyLabel, "${formatCost(miss / 1e6f * inPrice)} 元")
                    Box(
                        Modifier
                            .padding(vertical = 14.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(divider),
                    )
                    UsageRow(strings.usageOutput, strings.usageUnitPrice, strings.usagePricePerMillion.replace("{price}", "4"))
                    UsageRow("", strings.usageTokensLabel, "$out tokens")
                    UsageRow("", strings.usageMoneyLabel, "${formatCost(out / 1e6f * outPrice)} 元")
                }

                // 底部：进度圈 + 上下文占用
                Row(
                    modifier = Modifier
                        .padding(top = 22.dp)
                        .align(Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UsageRing(fraction = contextPct / 100f)
                    Spacer(Modifier.width(10.dp))
                    BasicText(
                        text = strings.usageContextOccupied.replace("{percent}", "$contextPct"),
                        style = TextStyle(color = colors.labelTertiary, fontSize = 13.sp),
                    )
                }
            }
        }
    }
}

/** 明细行：左标签 / 中标签 / 右值（官方三段式） */
@Composable
private fun UsageRow(left: String, mid: String, value: String) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = left,
            modifier = Modifier.width(110.dp),
            style = TextStyle(color = colors.labelPrimary, fontSize = 14.sp),
        )
        BasicText(
            text = mid,
            modifier = Modifier.width(64.dp),
            style = TextStyle(color = colors.labelTertiary, fontSize = 14.sp),
        )
        BasicText(
            text = value,
            modifier = Modifier.weight(1f),
            style = TextStyle(color = colors.labelPrimary, fontSize = 14.sp, textAlign = TextAlign.Right),
        )
    }
}

/** 上下文占用进度圈：整圈灰环 + 品牌色弧 */
@Composable
private fun UsageRing(fraction: Float) {
    val colors = LocalChatColors.current
    Canvas(Modifier.size(16.dp)) {
        val stroke = 2.dp.toPx()
        val inset = stroke / 2
        drawCircle(color = colors.labelDimmed, style = Stroke(width = stroke))
        if (fraction > 0f) {
            drawArc(
                color = colors.brandPrimary,
                startAngle = -90f,
                sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
            )
        }
    }
}

/** 金额格式：最多 6 位小数并去掉尾随 0（官方样式 0.001753 元） */
private fun formatCost(value: Float): String {
    if (value <= 0f) return "0"
    val text = String.format(java.util.Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
    return text
}
