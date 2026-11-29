package com.shaniuchat.android.feature.sessions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.core.i18n.AppLocale
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.Strings
import com.shaniuchat.android.design.component.DsContextMenu
import com.shaniuchat.android.design.component.DsContextMenuItem
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.design.theme.LocalChatTypography
import com.shaniuchat.android.domain.model.Session
import kotlin.math.roundToInt

private val EN_MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/**
 * 会话侧边栏。
 *
 * 结构对齐官方：整块更暗底色 + 顶部胶囊搜索框 + 纯文字列表（无卡片、无分割线）
 * + 底部用户区，宽度按屏宽 80%（官方大屏实测约 308dp，随屏幕自适应）。
 *
 * 长按会话项弹出的是**锚定在项下方的浮动菜单**（官方实测形态），而非底部动作面板。
 *
 * 交互对齐官方（见 [DrawerState]）：面板随手指跟手位移，左滑关闭，
 * 主内容同步右移并卡片化，无变暗遮罩。
 */
@Composable
fun SessionDrawer(
    sessions: List<Session>,
    currentSessionId: String?,
    locale: AppLocale,
    /** 抽屉开合状态：驱动面板位移、遮罩透明度与滑动关闭 */
    state: DrawerState,
    onDismiss: () -> Unit,
    onSelect: (Session) -> Unit,
    onRename: (Session) -> Unit,
    onTogglePin: (Session) -> Unit,
    onDelete: (Session) -> Unit,
    onMultiSelect: (Session) -> Unit,
    onOpenSettings: () -> Unit,
    /** 发起实时语音通话（官方 call_deep_seek） */
    onStartCall: () -> Unit = {},
    /** 多选模式：标题栏显示「选择对话」并可勾选 */
    selectionMode: Boolean = false,
    /** 多选模式下已勾选的会话 id */
    selectedIds: Set<String> = emptySet(),
    /** 进入多选模式；带入会话则同时勾选它 */
    onEnterSelectionMode: (Session?) -> Unit = {},
    /** 切换某个会话的勾选状态 */
    onToggleSelected: (Session) -> Unit = {},
    /** 退出多选模式 */
    onExitSelectionMode: () -> Unit = {},
    /** 批量置顶 / 取消置顶 */
    onBatchPin: (Boolean) -> Unit = {},
    /** 批量删除 */
    onBatchDelete: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }
    var menuAnchor by remember { mutableStateOf<MenuAnchor?>(null) }

    val density = LocalDensity.current
    // 官方菜单右边缘与列表项右边缘对齐，而非左对齐
    val menuWidth = with(density) { 190.dp.toPx() }
    // DsContextMenu：4 项 × 44dp + 上下各 6dp 内边距 = 188dp
    val menuHeight = with(density) { (44 * 4 + 12).dp.toPx() }
    val menuGap = with(density) { 4.dp.toPx() }
    val menuMargin = with(density) { 8.dp.toPx() }

    val filtered = remember(sessions, query) {
        if (query.isBlank()) {
            sessions
        } else {
            sessions.filter { it.title.contains(query, ignoreCase = true) }
        }
    }
    val groups = remember(filtered) { groupSessions(filtered) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // 面板宽度 = 屏宽 80%；跟手位移按面板自身宽度换算，保证与主内容的 push 位移严格一致
        val panelWidthPx = constraints.maxWidth * DRAWER_WIDTH_FRACTION

        // 模态拦截层：官方实测没有可见的遮罩变暗，但点击主内容区域会关闭抽屉，
        // 因此这里保持全屏可点、不绘制底色。
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth(DRAWER_WIDTH_FRACTION)
                .fillMaxHeight()
                // 跟手位移：展开比例 0→1 对应面板从屏外左侧滑入到贴边。
                // graphicsLayer 只变换它**后面**的绘制；背景必须放在它之后，
                // 否则底色会留在面板最终位置，拖动一开始就盖住主内容左侧。
                .graphicsLayer { translationX = -(1f - state.fraction) * panelWidthPx }
                .background(colors.sidebarFill)
                // 消费点击：否则点在侧边栏空白处会穿透到全屏遮罩，把抽屉意外关掉
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { menuAnchor = null },
                )
                // 开合手势统一由外层容器处理（与 Material3 一致），
                // 这样遮罩区与面板内都能跟手拖动，避免两处手势重复接管。
                // 背景延伸到状态栏，内容避让系统栏
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical),
                ),
        ) {
            if (selectionMode) {
                DrawerSelectionHeader(
                    title = if (selectedIds.isEmpty()) {
                        strings.selectChatsTitle
                    } else {
                        strings.batchSelectedCount(selectedIds.size)
                    },
                    onClose = onExitSelectionMode,
                )
            } else {
                DrawerSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = strings.searchHint,
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(top = ChatDimens.spaceSm, bottom = ChatDimens.spaceSm),
            ) {
                groups.forEachIndexed { index, group ->
                    item(key = "header-${group.key}") {
                        DrawerGroupHeader(
                            label = groupLabel(group.key, strings, locale),
                            // 官方的「多选」入口挂在列表顶部首个分组标题行右侧
                            trailing = if (!selectionMode && index == 0) {
                                { DrawerMultiSelectEntry(onClick = { onEnterSelectionMode(null) }) }
                            } else {
                                null
                            },
                        )
                    }
                    items(group.sessions, key = { it.id }) { session ->
                        DrawerSessionRow(
                            title = session.title.ifBlank { strings.untitledSession },
                            selected = session.id == currentSessionId,
                            selectionMode = selectionMode,
                            checked = session.id in selectedIds,
                            onClick = {
                                if (selectionMode) onToggleSelected(session) else onSelect(session)
                            },
                            onLongClick = { getBounds ->
                                menuAnchor = MenuAnchor(session, getBounds)
                            },
                            // 官方实测：当前会话行尾的 ⋯ 单击即弹菜单（与长按同菜单）
                            onMenuClick = { getBounds ->
                                menuAnchor = MenuAnchor(session, getBounds)
                            },
                        )
                    }
                }
            }

            if (selectionMode) {
                DrawerBatchBar(
                    enabled = selectedIds.isNotEmpty(),
                    onPin = { onBatchPin(true) },
                    onUnpin = { onBatchPin(false) },
                    onDelete = onBatchDelete,
                )
            } else {
                DrawerBottomBar(
                    title = strings.appName,
                    onMore = onOpenSettings,
                    onStartCall = onStartCall,
                )
            }
        }

        if (menuAnchor != null) {
            // 菜单打开时先吃掉外部点击：点其它会话行/空白处只关闭菜单，
            // 不穿透到会话行触发切会话，也不误关抽屉（与聊天区菜单一致）。
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { menuAnchor = null },
                    ),
            )
        }

        menuAnchor?.let { anchor ->
            DsContextMenu(
                items = buildList {
                    add(
                        DsContextMenuItem(
                            label = strings.renameSession,
                            icon = OfficialIcons.Edit,
                        ) {
                            menuAnchor = null
                            onRename(anchor.session)
                        },
                    )
                    add(
                        DsContextMenuItem(
                            label = if (anchor.session.pinned) strings.unpinSession else strings.pinSession,
                            icon = if (anchor.session.pinned) OfficialIcons.Unpin else OfficialIcons.Pin,
                        ) {
                            menuAnchor = null
                            onTogglePin(anchor.session)
                        },
                    )
                    add(
                        DsContextMenuItem(
                            label = strings.multiSelect,
                            icon = OfficialIcons.Checklist,
                        ) {
                            menuAnchor = null
                            onMultiSelect(anchor.session)
                        },
                    )
                    add(
                        DsContextMenuItem(
                            label = strings.deleteSession,
                            icon = OfficialIcons.Trash,
                            destructive = true,
                        ) {
                            menuAnchor = null
                            onDelete(anchor.session)
                        },
                    )
                },
                modifier = Modifier.offset {
                    val bounds = anchor.bounds()
                    // 面板位移用的是 graphicsLayer（绘制期变换），boundsInRoot() 不含这部分；
                    // 菜单是面板的兄弟节点，因此要手动补上跟手位移，半开/关动画期间也贴着行。
                    val panelTranslationX = -(1f - state.fraction) * panelWidthPx
                    val maxX = (constraints.maxWidth - menuWidth - menuMargin)
                        .coerceAtLeast(menuMargin)
                    val x = (bounds.right - menuWidth + panelTranslationX)
                        .coerceIn(menuMargin, maxX)
                    val below = bounds.bottom + menuGap
                    // 下方放不下就翻到行上方；两种方向都做边界夹取，保证四项都点得到
                    val y = if (below + menuHeight > constraints.maxHeight) {
                        (bounds.top - menuHeight - menuGap).coerceAtLeast(0f)
                    } else {
                        below
                    }
                    IntOffset(x.roundToInt(), y.roundToInt())
                },
            )
        }
    }
}

/**
 * 菜单锚点。[bounds] 返回会话行**当前**的根坐标：LazyColumn 滚动时由行自身更新状态，
 * 菜单的 offset lambda 读取该状态，避免锚点停在打开菜单那一刻的旧位置。
 */
private data class MenuAnchor(val session: Session, val bounds: () -> Rect)

@Composable
private fun DrawerSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(38.dp)
            .clip(CircleShape)
            .background(colors.bgLayer2)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIcon(
            vector = OfficialIcons.Search,
            tint = colors.labelTertiary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                BasicText(
                    text = placeholder,
                    style = TextStyle(color = colors.labelTertiary, fontSize = 15.sp),
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = TextStyle(color = colors.labelPrimary, fontSize = 15.sp),
                cursorBrush = SolidColor(colors.brandPrimary),
            )
        }
    }
}

@Composable
private fun DrawerGroupHeader(
    label: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = TextStyle(color = colors.labelCaption, fontSize = 13.sp),
        )
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerSessionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Rect) -> Unit,
    selectionMode: Boolean = false,
    checked: Boolean = false,
    onMenuClick: (() -> Rect) -> Unit = {},
) {
    val colors = LocalChatColors.current
    val typography = LocalChatTypography.current
    // 用状态保存行位置：列表滚动时 onGloballyPositioned 会更新，
    // 已打开的菜单通过 getBounds 读到最新值，不会停在旧位置。
    val bounds = remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(ChatDimens.radiusSm))
            // 官方当前会话行 = 蓝灰底（#2A3141，即 chipFill）+ 品牌蓝标题 + 行尾灰色 ⋯
            .background(if (selected && !selectionMode) colors.chipFill else Color.Transparent)
            .onGloballyPositioned { bounds.value = it.boundsInRoot() }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = { onLongClick { bounds.value } },
            )
            .padding(start = if (selectionMode) 12.dp else 12.dp, end = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                DrawerCheckCircle(checked = checked)
                Spacer(Modifier.width(10.dp))
            }
            BasicText(
                text = title,
                style = typography.small.copy(
                    color = if (selected && !selectionMode) colors.brandText else colors.labelPrimary,
                    fontSize = 15.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected && !selectionMode) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onMenuClick { bounds.value } },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    DsIcon(
                        vector = OfficialIcons.Ellipsis,
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * 多选态的圆圈复选框。
 *
 * 官方实测：未选中是空心圆环（约 18dp），选中是品牌蓝实心圆 + 白色对勾。
 */
@Composable
private fun DrawerCheckCircle(checked: Boolean) {
    val colors = LocalChatColors.current
    val accent = colors.brandPrimary
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(if (checked) accent else Color.Transparent)
            .then(
                if (checked) {
                    Modifier
                } else {
                    Modifier.border(1.5.dp, colors.labelTertiary, CircleShape)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Canvas(Modifier.size(12.dp)) {
                val w = size.width
                val h = size.height
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.22f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.72f)
                    lineTo(w * 0.78f, h * 0.30f)
                }
                drawPath(
                    path = path,
                    color = colors.labelPrimaryForeground,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 1.8.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
                )
            }
        }
    }
}

/** 多选模式标题栏：「选择对话」/「已选择 N 个对话」+ 右上关闭 */
@Composable
private fun DrawerSelectionHeader(title: String, onClose: () -> Unit) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)
            .height(38.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = title,
            style = TextStyle(color = colors.labelPrimary, fontSize = 18.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(colors.bgLayer3)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.Close,
                tint = colors.labelSecondary,
                modifier = Modifier.size(11.dp),
            )
        }
    }
}

/** 多选模式底部操作栏：置顶 | 删除 */
@Composable
private fun DrawerBatchBar(
    enabled: Boolean,
    onPin: () -> Unit,
    onUnpin: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    Column {
        // 顶部分隔线
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.bgLayer3),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DrawerBatchAction(
                label = strings.pinSession,
                icon = OfficialIcons.Pin,
                enabled = enabled,
                destructive = false,
                onClick = onPin,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .height(20.dp)
                    .width(0.5.dp)
                    .background(colors.bgLayer3),
            )
            DrawerBatchAction(
                label = strings.deleteSession,
                icon = OfficialIcons.Trash,
                enabled = enabled,
                destructive = true,
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DrawerBatchAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    destructive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalChatColors.current
    val tint = when {
        !enabled -> colors.labelTertiary
        destructive -> colors.stateErrorPrimary
        else -> colors.labelPrimary
    }
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIcon(vector = icon, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        BasicText(text = label, style = TextStyle(color = tint, fontSize = 16.sp))
    }
}

/** 正常态列表顶部的多选入口图标 */
@Composable
private fun DrawerMultiSelectEntry(onClick: () -> Unit) {
    val colors = LocalChatColors.current
    Box(
        modifier = Modifier
            .size(16.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        DsIcon(
            vector = OfficialIcons.Checklist,
            tint = colors.labelSecondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun DrawerBottomBar(
    title: String,
    onMore: () -> Unit,
    onStartCall: () -> Unit,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 官方底栏：44dp 圆形头像 + 名字（间距极小），右侧 ⋯（设置）与列表右缘对齐
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.bgLayer3),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = title.take(1).uppercase(),
                style = TextStyle(color = colors.labelSecondary, fontSize = 16.sp),
            )
        }
        Spacer(Modifier.width(10.dp))
        BasicText(
            text = title,
            style = TextStyle(color = colors.labelPrimary, fontSize = 17.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        // 「打电话」：官方通话是会话级功能，入口与设置同级放在底部
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onStartCall,
                )
                .semantics { contentDescription = strings.callDeepSeek },
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.PhoneOutline,
                tint = colors.labelSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onMore,
                ),
            contentAlignment = Alignment.Center,
        ) {
            DsIcon(
                vector = OfficialIcons.Ellipsis,
                tint = colors.labelSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun groupLabel(key: SessionGroupKey, strings: Strings, locale: AppLocale): String =
    when (key) {
        SessionGroupKey.Pinned -> strings.pinSession
        SessionGroupKey.Today -> strings.groupToday
        SessionGroupKey.Yesterday -> strings.groupYesterday
        SessionGroupKey.Last7Days -> strings.groupLast7Days
        SessionGroupKey.Last30Days -> strings.groupLast30Days
        is SessionGroupKey.Month ->
            if (locale == AppLocale.ZH_CN) {
                "${key.year}年${key.month}月"
            } else {
                "${EN_MONTHS[key.month - 1]} ${key.year}"
            }
    }
