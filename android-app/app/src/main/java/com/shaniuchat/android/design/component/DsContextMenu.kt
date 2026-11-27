package com.shaniuchat.android.design.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

data class DsContextMenuItem(
    val label: String,
    /** 官方矢量图标，由 OfficialIcons 提供 */
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * 浮动上下文菜单。
 *
 * 形态取自官方实测：锚定在被长按的列表项下方、右边缘与项右边缘对齐，
 * 圆角 12dp、背景 #3C3C3D（比所在面板亮一层），每项 44dp。
 * **项之间有一条贯穿全宽的分割线**（官方实测存在，不可省略）。
 */
@Composable
fun DsContextMenu(
    items: List<DsContextMenuItem>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalChatColors.current

    Column(
        modifier = modifier
            .width(190.dp)
            .shadow(elevation = 12.dp, shape = RoundedCornerShape(ChatDimens.radiusMd))
            .clip(RoundedCornerShape(ChatDimens.radiusMd))
            .background(colors.menu)
            .padding(vertical = 6.dp),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                // 分割线贯穿菜单全宽，从最左延伸到最右
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(ChatDimens.hairline)
                        .background(colors.borderL2),
                )
            }

            val contentColor =
                if (item.destructive) colors.stateErrorPrimary else colors.labelPrimary

            Row(
                modifier = Modifier
                    .width(190.dp)
                    .height(44.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = item.onClick,
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = rememberVectorPainter(item.icon),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(contentColor),
                )
                Spacer(Modifier.width(12.dp))
                BasicText(
                    text = item.label,
                    style = TextStyle(color = contentColor, fontSize = 15.sp),
                )
            }
        }
    }
}
