package com.shaniuchat.android.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 设置页的卡片式分组。
 *
 * 结构取自官方 App 实测：分组标题在卡片外上方，卡片为圆角 12dp 的浅一层容器，
 * 卡片左右各留 14dp；卡片内条目之间**不使用分割线**，靠行高与留白区分。
 * [title] 传 null 时不渲染标题（官方数据管理页的行卡片无分组标题）。
 */
@Composable
fun DsSettingsGroup(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalChatColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            BasicText(
                text = title,
                modifier = Modifier.padding(start = 30.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
                style = TextStyle(color = colors.labelCaption, fontSize = 13.sp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(ChatDimens.radiusMd))
                .background(colors.bgLayer2),
            content = content,
        )
    }
}

/**
 * 设置条目。
 *
 * 官方行高实测 44dp（文字节拍 132px@480dpi），图标 24dp。
 *
 * @param icon 左侧线性图标（24dp）；官方数据管理行无图标，可传 {}
 * @param value 右侧当前值文字，如「系统」「中文 (简体中文)」
 * @param destructive 标题显示为红色（官方「删除所有历史对话」行）
 */
@Composable
fun DsSettingsRow(
    title: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    showArrow: Boolean = true,
    destructive: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalChatColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(14.dp))
        BasicText(
            text = title,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = if (destructive) colors.stateErrorPrimary else colors.labelPrimary,
                fontSize = 16.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (value != null) {
            BasicText(
                text = value,
                style = TextStyle(color = colors.labelTertiary, fontSize = 15.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(4.dp))
        }
        if (showArrow) {
            ChevronIcon(tint = colors.labelTertiary)
        }
    }
}

/** 右侧「>」箭头 */
@Composable
fun ChevronIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Int = 16,
) {
    Canvas(modifier.size(size.dp)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.5.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(w * 0.36f, h * 0.24f),
            end = Offset(w * 0.64f, h * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.64f, h * 0.50f),
            end = Offset(w * 0.36f, h * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 顶部栏的圆形图标按钮（官方设置页的返回键样式） */
@Composable
fun DsCircleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalChatColors.current
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(colors.selector)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.Center, content = content)
    }
}

/** 顶部栏：圆形返回 + 居中标题 */
@Composable
fun DsTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalChatColors.current
    // 高度用 min 约束而非固定值：字号放大后标题不会被裁切
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.CenterStart)) {
            DsCircleIconButton(onClick = onBack) {
                BackArrowIcon(tint = colors.labelPrimary)
            }
        }
        BasicText(
            text = title,
            style = TextStyle(color = colors.labelPrimary, fontSize = 17.sp),
            maxLines = 1,
        )
        if (trailing != null) {
            Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
        }
    }
}
