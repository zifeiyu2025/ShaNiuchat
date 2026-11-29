package com.shaniuchat.android.feature.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.core.i18n.AppLocale
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.Strings
import com.shaniuchat.android.design.component.DsAlertDialog
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.component.DsInputDialog
import com.shaniuchat.android.design.component.DsToastHost
import com.shaniuchat.android.design.component.rememberDsToastState
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.domain.model.Session
import com.shaniuchat.android.feature.sessions.DRAWER_CONTENT_CORNER
import com.shaniuchat.android.feature.sessions.DRAWER_CONTENT_SHRINK
import com.shaniuchat.android.feature.sessions.DRAWER_WIDTH_FRACTION
import com.shaniuchat.android.feature.sessions.SessionDrawer
import com.shaniuchat.android.feature.sessions.SessionsViewModel
import com.shaniuchat.android.feature.sessions.rememberDrawerState
import kotlinx.coroutines.delay

/**
 * 主页。
 *
 * 结构对齐官方：左上汉堡打开侧边栏、右上「开启新对话」、中央欢迎内容或会话内容。
 * 只在已配置 API Key 时可达（未配置时由启动门槛页拦截，等价官方登录页）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    /** 发起实时语音通话 */
    onStartCall: () -> Unit = {},
    viewModel: SessionsViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel(),
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val context = LocalContext.current
    val settings by AppGraph.settingsStore.settings.collectAsStateWithLifecycle(initialValue = null)
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val current = sessions.firstOrNull { it.id == viewModel.currentSessionId }

    LaunchedEffect(viewModel.currentSessionId) {
        val id = viewModel.currentSessionId
        if (id == null) {
            // 当前会话被删除（或多选删除）：回到主页欢迎态
            chatViewModel.close()
        } else {
            chatViewModel.open(id)
        }
    }

    // 语音识别成功后直接发送：与文字发送走同一条路径，欢迎态会先建会话再发首条消息
    LaunchedEffect(viewModel, chatViewModel) {
        chatViewModel.setVoiceSendHandler { text ->
            val draft = chatViewModel.input
            chatViewModel.input = if (draft.isBlank()) text else "$draft $text"
            if (viewModel.currentSessionId == null) {
                viewModel.createSession { session -> chatViewModel.bindAndSend(session.id) }
            } else {
                chatViewModel.send()
            }
        }
    }

    // 侧边栏：任意位置横向滑动开合，主内容随抽屉同步右移（官方 push 效果）
    val drawer = rememberDrawerState()
    val density = LocalDensity.current

    // 侧栏打开时，系统返回（含边缘返回手势）先关闭侧栏，而不是退出应用（与官方一致）
    BackHandler(enabled = drawer.visible) { drawer.close() }
    // 多选模式：官方形态是侧边栏标题换成「选择对话」，条目前带圆圈，底部换操作栏
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 同一时刻只允许一个覆盖层
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    // 菜单切换到弹窗时若同帧替换，Compose 会复用同一个 Dialog 窗口导致新内容不显示，
    // 因此先关菜单、延迟一拍再打开下一个覆盖层
    var pendingOverlay by remember { mutableStateOf<Overlay?>(null) }
    val toast = rememberDsToastState()

    // 点击输入区以外的位置时收起键盘（原生常见做法：清焦点 + 隐藏 IME）。
    // 挂在全屏根节点上，顶栏、聊天空白处点击都能收起；
    // 落在输入区内的点击不处理，否则点输入框会刚聚焦就被清掉。
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    var inputArea by remember { mutableStateOf<Rect?>(null) }
    // 本节点在根坐标系里的位置：用于把输入区位置换算到本节点的局部坐标
    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    // 抽屉宽度 = 屏宽 80%（官方实测 926/1156），主内容同步右移同样距离
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val drawerWidthPx = with(density) { (screenWidth * DRAWER_WIDTH_FRACTION).toPx() }
    // 把量到的宽度同步给抽屉状态：它据此确定「收起 / 展开」两个停靠点
    SideEffect { drawer.updateWidth(drawerWidthPx) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.chatFill)
            .onGloballyPositioned { rootBounds = it.boundsInRoot() }
            // 官方手势：屏幕任意位置横向滑动即可开合侧边栏（不限于左边缘），
            // 与 Material3 ModalNavigationDrawer 挂在容器上的 anchoredDraggable 一致。
            // 停靠点只有「收起 / 展开」，拖不出界，收起态左滑自然没有任何位移；
            // 面板跟手移动，松手由它按位置与甩动速度吸附到开/关。
            .anchoredDraggable(
                state = drawer.anchored,
                orientation = Orientation.Horizontal,
            )
            // 点击别处收起键盘：只处理「按下后未明显移动」的点击，
            // 滚动/长按不受影响；不消费事件，子节点点击照常工作。
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // 按下点落在输入区内则不处理（输入区是根坐标，需换算到本节点局部坐标）
                    inputArea?.let { area ->
                        val local = area.translate(-rootBounds.left, -rootBounds.top)
                        if (local.contains(down.position)) return@awaitEachGesture
                    }
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            moved = true
                            break
                        }
                    }
                    if (!moved) {
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                // 官方 push 效果（1156x2510 @480dpi 实测）：抽屉展开时主内容像一张卡片
                // 整体右移，同时轻微缩小（全开时 95%），缩放原点在左缘中点——
                // 因此左缘始终贴住侧栏，上下各露出一小条底下的暗色抽屉层。
                // 用 graphicsLayer 只改绘制，不触发重组/重排。
                .graphicsLayer {
                    val fraction = drawer.fraction
                    translationX = fraction * drawerWidthPx
                    val scale = 1f - DRAWER_CONTENT_SHRINK * fraction
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    // 与官方一致：拖动一开始主内容就是一张带圆角的卡片，
                    // 左侧让出来的区域明确属于抽屉，而不是凭空预留的空白。
                    shape = RoundedCornerShape(DRAWER_CONTENT_CORNER)
                    clip = true
                }
                // 底色随展开比例从页面底浮到 bgBase
                // （实测 0.31 时 #141414、全开 #1D1D1D，页面底 #0F0F0F）
                .drawBehind {
                    drawRect(lerp(colors.chatFill, colors.bgBase, drawer.fraction))
                },
        ) {
            HomeTopBar(
                title = current?.title?.takeIf { it.isNotBlank() },
                onMenu = { drawer.open() },
                // 官方：新对话按钮只回到欢迎态，首条消息才落库（不预建空会话）
                onNewChat = { viewModel.close() },
                onToggleAutoRead = { toast.show(strings.autoReadAloud) },
            )

            // 主页即新对话（官方形态）：没有当前会话时也始终显示输入区，
            // 首条发送隐式创建会话；hero 用鲸鱼+欢迎语替代空会话的灰色提示
            ChatContent(
                viewModel = chatViewModel,
                // 所有「复制」入口（长按菜单、操作栏、代码块）都走这一处：
                // 真正写系统剪贴板，再提示一次
                onCopyText = { text ->
                    clipboard.setText(AnnotatedString(text))
                    toast.show(strings.copied)
                },
                onOpenUrl = { url -> openUrl(context, url) },
                onShowToast = { toast.show(it) },
                // 上报输入区位置：根节点据此判断点击是否落在输入区
                onInputAreaChange = { inputArea = it },
                hero = if (current == null) {
                    { WelcomeHero(strings = strings) }
                } else {
                    null
                },
                onSend = if (current == null) {
                    {
                        viewModel.createSession { chatViewModel.bindAndSend(it.id) }
                    }
                } else {
                    null
                },
            )
        }

        // 录音浮层挂在窗口最外层：官方的光晕一直铺到屏幕最下沿，
        // 若放在 ChatContent 里会被安全区裁掉一截。
        if (chatViewModel.voiceStatus != VoiceStatus.IDLE) {
            VoiceOverlay(
                status = chatViewModel.voiceStatus,
                levels = chatViewModel.voiceLevels,
                seconds = chatViewModel.voiceSeconds,
                swipeToCancel = chatViewModel.voiceSwipeToCancel,
            )
        }

        if (drawer.visible) {
            SessionDrawer(
                sessions = sessions,
                currentSessionId = viewModel.currentSessionId,
                locale = settings?.locale ?: AppLocale.ZH_CN,
                state = drawer,
                onDismiss = { drawer.close() },
                onSelect = {
                    viewModel.open(it)
                    drawer.close()
                },
                onRename = { overlay = Overlay.Rename(it) },
                onTogglePin = viewModel::togglePin,
                onDelete = { overlay = Overlay.Delete(it) },
                onMultiSelect = { session ->
                    selectionMode = true
                    selectedIds = setOf(session.id)
                },
                selectionMode = selectionMode,
                selectedIds = selectedIds,
                onEnterSelectionMode = { session ->
                    selectionMode = true
                    selectedIds = session?.let { setOf(it.id) } ?: emptySet()
                },
                onToggleSelected = { session ->
                    selectedIds = if (session.id in selectedIds) {
                        selectedIds - session.id
                    } else {
                        selectedIds + session.id
                    }
                },
                onExitSelectionMode = {
                    selectionMode = false
                    selectedIds = emptySet()
                },
                onBatchPin = { pin ->
                    val count = selectedIds.size
                    if (count > 0) overlay = Overlay.BatchPin(count, pin)
                },
                onBatchDelete = {
                    val count = selectedIds.size
                    if (count > 0) overlay = Overlay.BatchDelete(count)
                },
                onOpenSettings = {
                    drawer.close()
                    onOpenSettings()
                },
                onStartCall = {
                    drawer.close()
                    onStartCall()
                },
            )
        }

        DsToastHost(
            state = toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp),
        )
    }

    LaunchedEffect(pendingOverlay) {
        val target = pendingOverlay ?: return@LaunchedEffect
        delay(200)
        overlay = target
        pendingOverlay = null
    }

    when (val current = overlay) {
        is Overlay.Rename -> DsInputDialog(
            title = strings.renameSessionTitle,
            initialValue = current.session.title,
            confirmText = strings.save,
            cancelText = strings.cancel,
            onDismiss = { overlay = null },
            onConfirm = { title ->
                viewModel.rename(current.session, title)
                overlay = null
            },
        )

        is Overlay.Delete -> DsAlertDialog(
            title = strings.deleteSession,
            message = strings.sessionDeleteMessage,
            confirmText = strings.sessionDeleteConfirm,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                viewModel.delete(current.session)
                overlay = null
            },
            onDismissRequest = { overlay = null },
        )

        is Overlay.BatchDelete -> DsAlertDialog(
            title = strings.batchDeleteAlertTitle(current.count),
            message = strings.batchDeleteDescription,
            confirmText = strings.deleteSession,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                viewModel.deleteMany(sessions.filter { it.id in selectedIds })
                toast.show(strings.batchDeleteSuccessToast(current.count))
                selectionMode = false
                selectedIds = emptySet()
                overlay = null
            },
            onDismissRequest = { overlay = null },
        )

        is Overlay.BatchPin -> {
            val target = sessions.filter { it.id in selectedIds }
            // 选中的会话若已全部置顶，则这次操作是取消置顶
            val pin = !target.all { it.pinned }
            DsAlertDialog(
                title = if (pin) {
                    strings.batchPinAlert(current.count)
                } else {
                    strings.batchUnpinAlert(current.count)
                },
                confirmText = if (pin) strings.pinSession else strings.unpinSession,
                dismissText = strings.cancel,
                destructive = false,
                onConfirm = {
                    viewModel.pinMany(target, pin)
                    toast.show(
                        if (pin) {
                            strings.batchPinSuccessToast(current.count)
                        } else {
                            strings.batchUnpinSuccessToast(current.count)
                        },
                    )
                    selectionMode = false
                    selectedIds = emptySet()
                    overlay = null
                },
                onDismissRequest = { overlay = null },
            )
        }

        null -> Unit
    }
}

/** 主页上的覆盖层：会话操作菜单 / 重命名 / 删除确认，互斥出现 */
private sealed interface Overlay {
    data class Rename(val session: Session) : Overlay
    data class Delete(val session: Session) : Overlay
    /** 批量删除确认 */
    data class BatchDelete(val count: Int) : Overlay

    /** 批量置顶 / 取消置顶确认 */
    data class BatchPin(val count: Int, val pin: Boolean) : Overlay
}

@Composable
private fun HomeTopBar(
    title: String?,
    onMenu: () -> Unit,
    onNewChat: () -> Unit,
    onToggleAutoRead: () -> Unit,
) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconSlot(onClick = onMenu) {
            DsIcon(
                vector = OfficialIcons.Menu,
                tint = colors.labelPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(ChatDimens.spaceXs))
        BasicText(
            text = title.orEmpty(),
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = colors.labelPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // 顶栏右侧依次为「自动朗读」与「开启新对话」；图标均为官方 APK 提取的矢量
        CircleIconSlot(onClick = onToggleAutoRead) {
            DsIcon(
                vector = OfficialIcons.MuteAudio,
                tint = colors.labelPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        CircleIconSlot(onClick = onNewChat) {
            DsIcon(
                vector = OfficialIcons.NewChat,
                tint = colors.labelPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun CircleIconSlot(onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = LocalChatColors.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** 主页欢迎态 hero：鲸鱼 + 欢迎语（官方欢迎页的居中内容） */
@Composable
private fun WelcomeHero(strings: Strings) {
    val colors = LocalChatColors.current
    // 撑满宽度再内部居中：字号缩放下窄宽度子项在容器里的居中会错位（同灰色提示分支的处理）
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 官方欢迎页：鲸鱼 Logo（chat_welcome_logo，实测渲染 38.7x29.3dp）+ 20sp 欢迎语
        DsIcon(
            vector = OfficialIcons.Whale,
            tint = colors.brandPrimary,
            modifier = Modifier.size(width = 39.dp, height = 29.dp),
        )
        Spacer(Modifier.height(19.dp))
        BasicText(
            text = strings.welcomeMessageChat250808,
            style = TextStyle(
                color = colors.labelPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}


/** 用系统浏览器打开链接 */
private fun openUrl(context: android.content.Context, url: String) {
    val intent = android.content.Intent(
        android.content.Intent.ACTION_VIEW,
        android.net.Uri.parse(url),
    ).apply {
        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
