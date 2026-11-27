package com.shaniuchat.android.feature.chat.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.domain.model.SearchItem

/**
 * 搜索来源胶囊。
 *
 * 官方实测形态：1dp 细边框的圆角胶囊，左侧若干个**互相重叠**的圆形 favicon，
 * 右侧「N 个网页」。胶囊底色与页面一致，靠边框区分。
 */
@Composable
fun SearchSourcePill(
    count: Int,
    iconUrls: List<String>,
    label: String,
    onClick: () -> Unit,
) {
    val colors = LocalChatColors.current
    val shown = iconUrls.filter { it.isNotBlank() }.take(4)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .border(1.dp, colors.borderL2, RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (shown.isNotEmpty()) {
            Row(
                modifier = Modifier.width(
                    20.dp + 13.dp * (shown.size - 1),
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                shown.forEachIndexed { index, url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(20.dp)
                            .offset(x = if (index == 0) 0.dp else (-7).dp)
                            .clip(CircleShape)
                            .border(1.5.dp, colors.chatFill, CircleShape),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
        }
        BasicText(
            text = label,
            style = TextStyle(color = colors.chatBodyText, fontSize = 15.sp),
        )
    }
}

/**
 * 来源面板：底部弹层，列出全部搜索结果。
 *
 * 与 [com.shaniuchat.android.design.component.DsPickerSheet] 同构（整屏遮罩 + 底部圆角面板），
 * 但内容为可滚动的来源列表而非单选。
 */
@Composable
fun SearchSourceSheet(
    title: String,
    items: List<SearchItem>,
    onDismiss: () -> Unit,
    onOpen: (SearchItem) -> Unit,
) {
    val colors = LocalChatColors.current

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
                    .heightIn(max = 520.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = ChatDimens.radiusLg,
                            topEnd = ChatDimens.radiusLg,
                        ),
                    )
                    .background(colors.bgLayer2)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    // Dialog 独立窗口取不到 navigationBars inset，用固定留白避让手势条
                    .padding(bottom = 48.dp),
            ) {
                BasicText(
                    text = title,
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 12.dp),
                    style = TextStyle(color = colors.labelSecondary, fontSize = 14.sp),
                )

                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    items.forEach { item ->
                        SourceRow(item = item, onClick = { onOpen(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceRow(item: SearchItem, onClick: () -> Unit) {
    val colors = LocalChatColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (!item.siteIcon.isNullOrBlank()) {
            AsyncImage(
                model = item.siteIcon,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.borderL2, CircleShape),
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            BasicText(
                text = item.title,
                style = TextStyle(color = colors.chatBodyText, fontSize = 15.sp, lineHeight = 21.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.siteName.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                BasicText(
                    text = item.siteName,
                    style = TextStyle(color = colors.labelTertiary, fontSize = 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!item.snippet.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = item.snippet,
                    style = TextStyle(color = colors.labelTertiary, fontSize = 13.sp, lineHeight = 19.sp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
