package com.shaniuchat.android.feature.sessions

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.core.i18n.AppLocale
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.Strings
import com.shaniuchat.android.design.component.MoreIcon
import com.shaniuchat.android.design.component.SearchIcon
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.design.theme.LocalChatTypography
import com.shaniuchat.android.domain.model.Session

private val EN_MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/**
 * 会话侧边栏。
 *
 * 结构对齐官方：整块更暗底色 + 顶部胶囊搜索框 + 纯文字列表（无卡片、无分割线）
 * + 底部用户区。宽度 300dp（官方实测 299dp）。
 */
@Composable
fun SessionDrawer(
    sessions: List<Session>,
    currentSessionId: String?,
    locale: AppLocale,
    onDismiss: () -> Unit,
    onSelect: (Session) -> Unit,
    onLongPress: (Session) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }

    val filtered = remember(sessions, query) {
        if (query.isBlank()) {
            sessions
        } else {
            sessions.filter { it.title.contains(query, ignoreCase = true) }
        }
    }
    val groups = remember(filtered) { groupSessions(filtered) }

    Box(modifier.fillMaxSize()) {
        // 遮罩：点击关闭
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            modifier = Modifier
                .width(300.dp)
                .fillMaxHeight()
                .background(colors.sidebarFill)
                // 消费点击：否则点在侧边栏空白处会穿透到全屏遮罩，把抽屉意外关掉
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                // 背景延伸到状态栏，内容避让系统栏
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical),
                ),
        ) {
            DrawerSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = strings.searchHint,
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = ChatDimens.spaceSm,
                    bottom = ChatDimens.spaceSm,
                ),
            ) {
                groups.forEach { group ->
                    item(key = "header-${group.key}") {
                        DrawerGroupHeader(
                            label = groupLabel(group.key, strings, locale),
                        )
                    }
                    items(group.sessions, key = { it.id }) { session ->
                        DrawerSessionRow(
                            title = session.title.ifBlank { strings.untitledSession },
                            selected = session.id == currentSessionId,
                            onClick = { onSelect(session) },
                            onLongClick = { onLongPress(session) },
                        )
                    }
                }
            }

            DrawerBottomBar(
                title = strings.appName,
                onMore = onOpenSettings,
            )
        }
    }
}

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
        SearchIcon(tint = colors.labelTertiary)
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
private fun DrawerGroupHeader(label: String) {
    val colors = LocalChatColors.current
    BasicText(
        text = label,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
        style = TextStyle(color = colors.labelCaption, fontSize = 13.sp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerSessionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalChatColors.current
    val typography = LocalChatTypography.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(ChatDimens.radiusSm))
            .background(if (selected) colors.interactiveBgHover else Color.Transparent)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = title,
            style = typography.small.copy(color = colors.labelPrimary, fontSize = 15.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DrawerBottomBar(title: String, onMore: () -> Unit) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.bgLayer3),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = title.take(1).uppercase(),
                style = TextStyle(color = colors.labelSecondary, fontSize = 14.sp),
            )
        }
        Spacer(Modifier.width(10.dp))
        BasicText(
            text = title,
            style = TextStyle(color = colors.labelPrimary, fontSize = 16.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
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
            MoreIcon(tint = colors.labelSecondary)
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
