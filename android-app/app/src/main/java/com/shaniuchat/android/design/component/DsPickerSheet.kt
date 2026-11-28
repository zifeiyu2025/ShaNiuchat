package com.shaniuchat.android.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 单选对话框。
 *
 * 官方实测形态（模拟器截图对齐）：**居中对话框**（不是底部面板）——
 * 宽约 280dp、圆角 20dp、标题居中、标题下与按钮上各一条 1dp 分隔线，
 * 选项左侧是单选圆圈（选中为实心圆点，非打勾），底部居中品牌色「确认」。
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

    // 宽度 = 屏宽 75%（官方实测 867/1156 ≈ 0.75，约 289dp），平板上限 300dp
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.bgLayer2),
        ) {
            // 标题：居中
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = title,
                    style = TextStyle(
                        color = colors.labelPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }

            DsPickerDivider()

            options.forEachIndexed { index, label ->
                val selected = index == temp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { temp = index }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioDot(selected = selected)
                    Spacer(Modifier.width(12.dp))
                    BasicText(
                        text = label,
                        style = TextStyle(color = colors.labelPrimary, fontSize = 16.sp),
                    )
                }
            }

            DsPickerDivider()

            // 底部「确认」：居中品牌色文字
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
                    style = TextStyle(
                        color = colors.brandPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

/** 1dp 分割线 */
@Composable
private fun DsPickerDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LocalChatColors.current.borderL1),
    )
}

/** 单选圆圈：选中为「环 + 实心点」，未选中只有灰环（官方不用打勾） */
@Composable
private fun RadioDot(selected: Boolean) {
    val colors = LocalChatColors.current
    val ringColor = if (selected) colors.labelPrimary else colors.labelTertiary
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(2.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(colors.labelPrimary),
            )
        }
    }
}
