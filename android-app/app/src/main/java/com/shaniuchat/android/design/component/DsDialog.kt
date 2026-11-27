package com.shaniuchat.android.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 自绘确认弹窗。
 *
 * 用 Compose 的 [Dialog] 承载（平台窗口，非 Material 组件），内容全部自绘，
 * 因此不使用 Material3 的 AlertDialog。
 *
 * 形态对齐官方实测（真机 1156x2510）：
 * 宽约 265dp、底色 #333333、标题与正文**居中**，
 * 下方是全宽胶囊主按钮（破坏性操作为红色），再下面是「取消」文字按钮。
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

    // 用 Popup 自绘遮罩：官方弹窗背后是全黑，Dialog 的系统 dim 做不到不透明
    Popup(
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 265.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.bgLayer3)
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BasicText(
                    text = title,
                    style = TextStyle(
                        color = colors.labelPrimary,
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    ),
                )

                if (message != null) {
                    Spacer(Modifier.height(10.dp))
                    BasicText(
                        text = message,
                        style = TextStyle(
                            color = colors.labelSecondary,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }

                Spacer(Modifier.height(30.dp))

                // 主按钮：全宽胶囊
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (destructive) colors.stateErrorPrimary else colors.brandPrimary)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onConfirm,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = confirmText,
                        style = TextStyle(color = colors.labelPrimaryForeground, fontSize = 16.sp),
                    )
                }

                if (dismissText != null) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDismissRequest,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = dismissText,
                            style = TextStyle(color = colors.labelSecondary, fontSize = 16.sp),
                        )
                    }
                }
            }
        }
    }
}
