package com.shaniuchat.android.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 底部单选面板。
 *
 * 官方 App 的「外观」「语言」都用这个形态：整屏遮罩 + 底部圆角面板 +
 * 单选列表（选中项右侧打勾）+ 底部「确认」。与 Web 端的分段控件不同，
 * 因此不复用 [DsSegmented]。
 */
@Composable
fun DsPickerSheet(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val colors = LocalChatColors.current
    var temp by remember { mutableIntStateOf(selectedIndex) }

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
                    .clip(
                        RoundedCornerShape(
                            topStart = ChatDimens.radiusLg,
                            topEnd = ChatDimens.radiusLg,
                        ),
                    )
                    .background(colors.bgLayer2)
                    // 消费点击，避免点击面板时穿透到遮罩触发关闭
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    // Dialog 是独立窗口，navigationBars inset 在其中通常为 0，
                    // 因此用固定底部留白避让手势条/导航栏
                    .padding(bottom = 48.dp),
            ) {
                BasicText(
                    text = title,
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 12.dp),
                    style = TextStyle(color = colors.labelSecondary, fontSize = 14.sp),
                )

                options.forEachIndexed { index, label ->
                    val selected = index == temp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { temp = index }
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = label,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(
                                color = if (selected) colors.labelPrimary else colors.labelSecondary,
                                fontSize = 16.sp,
                            ),
                        )
                        if (selected) {
                            CheckIcon(tint = colors.brandPrimary, modifier = Modifier.height(16.dp))
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            onConfirm(temp)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = confirmText,
                        style = TextStyle(color = colors.brandPrimary, fontSize = 16.sp),
                    )
                }
            }
        }
    }
}
