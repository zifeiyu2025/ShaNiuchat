package com.shaniuchat.android.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 自绘确认弹窗。
 *
 * 用 Compose 的 [Dialog] 承载（平台窗口，非 Material 组件），内容全部自绘，
 * 因此不使用 Material3 的 AlertDialog。
 */
@Composable
fun DsAlertDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    message: String? = null,
    dismissText: String? = null,
    destructive: Boolean = false,
) {
    val colors = LocalChatColors.current

    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(ChatDimens.radiusLg))
                .background(colors.bgLayer3)
                .padding(20.dp),
        ) {
            BasicText(
                text = title,
                style = TextStyle(
                    color = colors.labelPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )

            if (message != null) {
                Spacer(Modifier.height(ChatDimens.spaceMd))
                BasicText(
                    text = message,
                    style = TextStyle(
                        color = colors.labelSecondary,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                    ),
                )
            }

            Spacer(Modifier.height(ChatDimens.spaceXl))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChatDimens.spaceSm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dismissText != null) {
                    DsButton(
                        text = dismissText,
                        onClick = onDismissRequest,
                        variant = DsButtonVariant.Ghost,
                        size = DsButtonSize.Medium,
                    )
                }
                DsButton(
                    text = confirmText,
                    onClick = onConfirm,
                    variant = DsButtonVariant.Primary,
                    size = DsButtonSize.Medium,
                )
            }
        }
    }
}
