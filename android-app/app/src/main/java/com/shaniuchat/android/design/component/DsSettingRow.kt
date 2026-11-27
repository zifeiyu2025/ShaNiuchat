package com.shaniuchat.android.design.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

/** 设置分组标题 */
@Composable
fun DsSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalChatColors.current
    BasicText(
        text = text,
        modifier = modifier.padding(
            start = ChatDimens.pageHorizontal,
            end = ChatDimens.pageHorizontal,
            top = ChatDimens.spaceXl,
            bottom = ChatDimens.spaceSm,
        ),
        style = TextStyle(
            color = colors.labelCaption,
            fontSize = 13.sp,
        ),
    )
}

/**
 * 设置行：左侧标题/副标题，右侧尾部内容。
 * 传 [onClick] 时整行可点击并带按压反馈。
 */
@Composable
fun DsSettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalChatColors.current
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = ChatDimens.pageHorizontal, vertical = ChatDimens.spaceMd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(ChatDimens.spaceXxs),
        ) {
            BasicText(
                text = title,
                style = TextStyle(
                    color = colors.labelPrimary,
                    fontSize = 15.sp,
                ),
            )
            if (subtitle != null) {
                BasicText(
                    text = subtitle,
                    style = TextStyle(
                        color = colors.labelTertiary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    ),
                )
            }
        }

        if (trailing != null) {
            Spacer(Modifier.height(0.dp))
            trailing()
        }
    }
}
