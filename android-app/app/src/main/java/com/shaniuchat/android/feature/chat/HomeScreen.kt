package com.shaniuchat.android.feature.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shaniuchat.android.R
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.core.i18n.AppLocale
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.Strings
import com.shaniuchat.android.design.component.DsAlertDialog
import com.shaniuchat.android.design.component.DsButton
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.component.DsButtonSize
import com.shaniuchat.android.design.component.DsInputDialog
import com.shaniuchat.android.design.component.DsToastHost
import com.shaniuchat.android.design.component.MenuIcon
import com.shaniuchat.android.design.component.PlusIcon
import com.shaniuchat.android.design.component.rememberDsToastState
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.domain.model.Session
import com.shaniuchat.android.feature.sessions.SessionDrawer
import com.shaniuchat.android.feature.sessions.SessionsViewModel
import kotlinx.coroutines.delay

/**
 * 主页。
 *
 * 结构对齐官方：左上汉堡打开侧边栏、右上「开启新对话」、中央欢迎内容或会话内容。
 * 会话内容的消息区与发送逻辑在 P3 接入，此处先给出完整的视觉骨架。
 */
@Composable
fun HomeScreen(
    hasApiKey: Boolean,
    onOpenSettings: () -> Unit,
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
        viewModel.currentSessionId?.let { chatViewModel.open(it) }
    }

    var drawerOpen by remember { mutableStateOf(false) }
    // 多选模式：官方形态是侧边栏标题换成「选择对话」，条目前带圆圈，底部换操作栏
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 同一时刻只允许一个覆盖层
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    // 菜单切换到弹窗时若同帧替换，Compose 会复用同一个 Dialog 窗口导致新内容不显示，
    // 因此先关菜单、延迟一拍再打开下一个覆盖层
    var pendingOverlay by remember { mutableStateOf<Overlay?>(null) }
    val toast = rememberDsToastState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.chatFill),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            HomeTopBar(
                title = current?.title?.takeIf { it.isNotBlank() },
                onMenu = { drawerOpen = true },
                onNewChat = viewModel::createSession,
                onToggleAutoRead = { toast.show(strings.autoReadAloud) },
            )

            if (current == null) {
                WelcomeContent(
                    hasApiKey = hasApiKey,
                    strings = strings,
                    onStart = onOpenSettings,
                )
            } else {
                ChatContent(
                    viewModel = chatViewModel,
                    onCopyText = { toast.show(strings.copied) },
                    onOpenUrl = { url -> openUrl(context, url) },
                    onShowToast = { toast.show(it) },
                )
            }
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

        if (drawerOpen) {
            SessionDrawer(
                sessions = sessions,
                currentSessionId = viewModel.currentSessionId,
                locale = settings?.locale ?: AppLocale.ZH_CN,
                onDismiss = { drawerOpen = false },
                onSelect = {
                    viewModel.open(it)
                    drawerOpen = false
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
                    drawerOpen = false
                    onOpenSettings()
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
            MenuIcon(tint = colors.labelPrimary)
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
        // 顶栏右侧依次为「自动朗读」与「开启新对话」
        CircleIconSlot(onClick = onToggleAutoRead) {
            DsIcon(
                vector = OfficialIcons.MuteAudio,
                tint = colors.labelPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        CircleIconSlot(onClick = onNewChat) {
            PlusIcon(tint = colors.labelPrimary)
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

@Composable
private fun ColumnScope.WelcomeContent(
    hasApiKey: Boolean,
    strings: Strings,
    onStart: () -> Unit,
) {
    val colors = LocalChatColors.current
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = null,
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape),
        )
        Spacer(Modifier.height(ChatDimens.spaceXxl))
        BasicText(
            text = strings.welcomeMessageChat250808,
            style = TextStyle(
                color = colors.labelPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
        if (!hasApiKey) {
            Spacer(Modifier.height(ChatDimens.spaceXxl))
            DsButton(
                text = strings.apiKeyStart,
                onClick = onStart,
                size = DsButtonSize.Large,
            )
        }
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
