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
import com.shaniuchat.android.design.component.DsActionItem
import com.shaniuchat.android.design.component.DsActionSheet
import com.shaniuchat.android.design.component.DsAlertDialog
import com.shaniuchat.android.design.component.DsButton
import com.shaniuchat.android.design.component.DsButtonSize
import com.shaniuchat.android.design.component.DsInputDialog
import com.shaniuchat.android.design.component.DsToastHost
import com.shaniuchat.android.design.component.MenuIcon
import com.shaniuchat.android.design.component.PlusIcon
import com.shaniuchat.android.design.component.rememberDsToastState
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
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val settings by AppGraph.settingsStore.settings.collectAsStateWithLifecycle(initialValue = null)
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val current = sessions.firstOrNull { it.id == viewModel.currentSessionId }

    var drawerOpen by remember { mutableStateOf(false) }
    // 同一时刻只允许一个覆盖层
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    // 菜单切换到弹窗时若同帧替换，Compose 会复用同一个 Dialog 窗口导致新内容不显示，
    // 因此先关菜单、延迟一拍再打开下一个覆盖层
    var pendingOverlay by remember { mutableStateOf<Overlay?>(null) }
    val toast = rememberDsToastState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgBase),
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
            )

            if (current == null) {
                WelcomeContent(
                    hasApiKey = hasApiKey,
                    strings = strings,
                    onStart = onOpenSettings,
                )
            } else {
                SessionContent(
                    strings = strings,
                    onSendAttempt = { toast.show("对话功能将在 P3 接入") },
                )
            }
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
                onLongPress = { overlay = Overlay.Actions(it) },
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
        is Overlay.Actions -> DsActionSheet(
            items = listOf(
                DsActionItem(
                    if (current.session.pinned) strings.unpinSession else strings.pinSession,
                ) {
                    viewModel.togglePin(current.session)
                    overlay = null
                },
                DsActionItem(strings.renameSession) {
                    overlay = null
                    pendingOverlay = Overlay.Rename(current.session)
                },
                DsActionItem(strings.deleteSession, destructive = true) {
                    overlay = null
                    pendingOverlay = Overlay.Delete(current.session)
                },
            ),
            onDismiss = { overlay = null },
            cancelText = strings.cancel,
        )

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

        null -> Unit
    }
}

/** 主页上的覆盖层：会话操作菜单 / 重命名 / 删除确认，互斥出现 */
private sealed interface Overlay {
    val session: Session

    data class Actions(override val session: Session) : Overlay
    data class Rename(override val session: Session) : Overlay
    data class Delete(override val session: Session) : Overlay
}

@Composable
private fun HomeTopBar(
    title: String?,
    onMenu: () -> Unit,
    onNewChat: () -> Unit,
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

@Composable
private fun ColumnScope.SessionContent(
    strings: Strings,
    onSendAttempt: () -> Unit,
) {
    val colors = LocalChatColors.current
    var draft by remember { mutableStateOf("") }

    Column(Modifier.weight(1f).fillMaxWidth()) {
        Spacer(Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.inputMajor)
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) {
                    BasicText(
                        text = strings.chatInputPlaceholder,
                        style = TextStyle(color = colors.labelTertiary, fontSize = 15.sp),
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = colors.labelPrimary, fontSize = 15.sp),
                    cursorBrush = SolidColor(colors.brandPrimary),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (draft.isBlank()) colors.interactiveBgHover else colors.brandPrimary,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSendAttempt,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "↑",
                    style = TextStyle(
                        color = if (draft.isBlank()) colors.labelTertiary else colors.labelPrimaryForeground,
                        fontSize = 16.sp,
                    ),
                )
            }
        }
    }
}
