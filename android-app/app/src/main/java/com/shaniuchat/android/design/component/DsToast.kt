package com.shaniuchat.android.design.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import kotlinx.coroutines.delay

/** 轻量提示状态，配合 [DsToastHost] 使用 */
@Stable
class DsToastState {
    var message: String? by mutableStateOf(null)
        private set

    internal var version by mutableIntStateOf(0)
        private set

    private var lastMessage: String = ""

    internal val displayText: String get() = lastMessage

    fun show(text: String) {
        lastMessage = text
        message = text
        version++
    }

    fun dismiss() {
        message = null
    }
}

@Composable
fun rememberDsToastState(): DsToastState = remember { DsToastState() }

/**
 * 提示宿主。放在页面根 Box 的底部，由调用方控制对齐。
 * 2.4 秒后自动消失；重复调用 [DsToastState.show] 会重置计时。
 */
@Composable
fun DsToastHost(
    state: DsToastState,
    modifier: Modifier = Modifier,
) {
    val colors = LocalChatColors.current
    val visible = state.message != null

    LaunchedEffect(state.version) {
        if (visible) {
            delay(2400)
            state.dismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut() + slideOutVertically { it / 3 },
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(ChatDimens.radiusSm))
                .background(colors.toastBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            BasicText(
                text = state.displayText,
                style = TextStyle(
                    color = colors.labelPrimaryForeground,
                    fontSize = 13.sp,
                ),
            )
        }
    }
}
