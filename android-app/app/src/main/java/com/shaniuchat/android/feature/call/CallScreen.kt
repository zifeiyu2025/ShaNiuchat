package com.shaniuchat.android.feature.call

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.design.component.DsAlertDialog
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.domain.call.CallCaption
import com.shaniuchat.android.domain.call.CallError
import com.shaniuchat.android.domain.call.CallSession
import com.shaniuchat.android.domain.call.CallStatus
import kotlinx.coroutines.delay

/**
 * 实时语音通话界面。
 *
 * 官方形态（APK 资源与通知布局反查得到，见 `docs/official-ui-baselines.md`）：
 * - 全屏深色底，中央是**状态文字**（接通中 / 正在聆听 / 正在思考）
 * - 状态下方是**实时字幕**（可折叠）
 * - 底部两个圆形按钮：麦克风（静音切换）与红色挂断
 * - 顶部有「显示/收起通话字幕」开关
 *
 * 官方把通话做成前台通知 + 全屏页两套形态；这里只做全屏页。
 * 官方通话结束会弹「评价本次通话体验」，**本应用不做** —— 没有服务端，
 * 评价无处可提交。
 */
@Composable
fun CallScreen(
    session: CallSession,
    onHangUp: () -> Unit,
    onToggleMute: () -> Unit,
    onRedial: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current

    // 字幕默认展开，官方提供开关
    var captionsVisible by remember { mutableStateOf(true) }
    // 官方挂断前有二次确认
    var confirmingHangUp by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgBase)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶部：通话时长 + 字幕开关（官方 CallHeader）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (session.elapsedSeconds > 0) {
                    BasicText(
                        text = formatDuration(session.elapsedSeconds),
                        style = TextStyle(color = colors.labelTertiary, fontSize = 13.sp),
                    )
                }
                Spacer(Modifier.weight(1f))
                TextPill(
                    text = if (captionsVisible) strings.hideCallCaptions else strings.showCallCaptions,
                    onClick = { captionsVisible = !captionsVisible },
                )
            }

            Spacer(Modifier.height(56.dp))

            // 中央：状态文字 + 波形 + 字幕
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(
                        text = callStatusLabel(session, strings.callConnecting, strings.callListening,
                            strings.callThinking, strings.callEndedTitle),
                        style = TextStyle(
                            color = colors.labelPrimary,
                            fontSize = 22.sp,
                            textAlign = TextAlign.Center,
                        ),
                    )

                    Spacer(Modifier.height(28.dp))

                    CallWaveform(
                        active = session.status == CallStatus.LISTENING,
                        color = colors.labelPrimary,
                    )

                    if (captionsVisible && session.captions.isNotEmpty()) {
                        Spacer(Modifier.height(32.dp))
                        CaptionList(captions = session.captions)
                    }
                }
            }

            // 底部：麦克风 + 挂断；通话结束后改为重拨 + 返回
            if (session.status == CallStatus.ENDED) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(ChatDimens.radiusFull))
                            .background(colors.brandPrimary)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onRedial,
                            )
                            .padding(horizontal = 28.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DsIcon(
                                vector = OfficialIcons.CallRedial,
                                tint = colors.labelPrimaryForeground,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            BasicText(
                                text = strings.redialCall,
                                style = TextStyle(color = colors.labelPrimaryForeground, fontSize = 16.sp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(ChatDimens.radiusFull))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onExit,
                            )
                            .padding(horizontal = 28.dp, vertical = 10.dp),
                    ) {
                        BasicText(
                            text = strings.back,
                            style = TextStyle(color = colors.labelSecondary, fontSize = 15.sp),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 56.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleAction(
                        icon = if (session.muted) OfficialIcons.CallMicMute else OfficialIcons.CallMic,
                        description = if (session.muted) {
                            strings.turnOnMicrophone
                        } else {
                            strings.turnOffMicrophone
                        },
                        background = colors.bgLayer3,
                        tint = colors.labelPrimary,
                        onClick = onToggleMute,
                    )
                    Spacer(Modifier.width(40.dp))
                    CircleAction(
                        icon = OfficialIcons.CallHangUp,
                        description = strings.hangUpCall,
                        background = colors.stateErrorPrimary,
                        tint = colors.labelPrimaryForeground,
                        onClick = { confirmingHangUp = true },
                    )
                }
            }
        }

        // 异常态：顶部提示条
        session.error?.let { error ->
            CallErrorBanner(
                error = error,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp, start = 24.dp, end = 24.dp),
            )
        }
    }

    // 官方 ConfirmEndCallDialog：挂断前二次确认
    if (confirmingHangUp) {
        DsAlertDialog(
            title = strings.confirmEndCall,
            confirmText = strings.hangUpCall,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                confirmingHangUp = false
                onHangUp()
            },
            onDismissRequest = { confirmingHangUp = false },
        )
    }
}

/**
 * 通话状态文字。
 *
 * 官方在通话中显示「通话中 %s」（%s 是对方名），接通中显示「接通中」。
 */
private fun callStatusLabel(
    session: CallSession,
    connecting: String,
    listening: String,
    thinking: String,
    ended: String,
): String = when (session.status) {
    CallStatus.IDLE -> ""
    CallStatus.CONNECTING -> connecting
    CallStatus.LISTENING -> listening
    CallStatus.THINKING -> thinking
    CallStatus.ENDED -> ended
    // 异常态的说明由顶部横幅承担，中央不重复
    CallStatus.ERROR -> ""
}

/** 秒 → mm:ss */
private fun formatDuration(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%02d:%02d".format(m, s)
}

/**
 * 通话中的声波。
 *
 * 官方是一个上下对称的动态波形；这里用固定的呼吸动画近似，
 * 监听态才动。
 */
@Composable
private fun CallWaveform(active: Boolean, color: Color) {
    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(active) {
        while (active) {
            phase = (phase + 0.06f) % (2 * Math.PI.toFloat())
            delay(50)
        }
    }
    Canvas(
        modifier = Modifier
            .width(160.dp)
            .height(48.dp),
    ) {
        val bars = 20
        val step = size.width / bars
        val centerY = size.height / 2f
        val barWidth = 2.dp.toPx()
        for (i in 0 until bars) {
            // 中间高、两端低，形似官方声波包络
            val envelope = 1f - kotlin.math.abs(i - (bars - 1) / 2f) / (bars / 2f)
            val wave = if (active) {
                0.55f + 0.45f * kotlin.math.sin(phase + i * 0.55f)
            } else {
                0.5f
            }
            val half = (size.height / 2f) * (0.12f + 0.88f * envelope * wave)
            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                color = color.copy(alpha = 0.85f),
                topLeft = Offset(x, centerY - half),
                size = Size(barWidth, half * 2),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
            )
        }
    }
}

/**
 * 字幕列表。
 *
 * 官方字幕是逐句追加的，转写内容按时间顺序排列。
 */
@Composable
private fun CaptionList(captions: List<CallCaption>) {
    val colors = LocalChatColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        captions.takeLast(6).forEach { caption ->
            BasicText(
                text = caption.text,
                modifier = Modifier.padding(vertical = 6.dp),
                style = TextStyle(
                    color = if (caption.thinking) colors.labelTertiary else colors.chatBodyText,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}

/**
 * 顶部异常提示条。
 */
@Composable
private fun CallErrorBanner(error: CallError, modifier: Modifier = Modifier) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val text = when (error) {
        CallError.NETWORK -> strings.callNetworkErrorToast
        CallError.SERVICE -> strings.callServiceErrorTitle
        CallError.NO_AUDIO -> strings.callNoAudioTitle
        CallError.DAILY_LIMIT -> strings.dailyCallLimitTitle
        CallError.LENGTH_LIMIT -> strings.dailyCallLimitTitle
        CallError.PERMISSION_DENIED -> strings.microphonePermissionRequiredToast
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(ChatDimens.radiusMd))
            .background(colors.stateErrorPrimary.copy(alpha = 0.16f))
            .border(1.dp, colors.stateErrorPrimary.copy(alpha = 0.4f), RoundedCornerShape(ChatDimens.radiusMd))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                color = colors.stateErrorPrimary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

/**
 * 圆形操作按钮。
 */
@Composable
private fun CircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    background: Color,
    tint: Color,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 64.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        DsIcon(
            vector = icon,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * 文字胶囊按钮（顶部字幕开关）。
 */
@Composable
private fun TextPill(text: String, onClick: () -> Unit) {
    val colors = LocalChatColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(ChatDimens.radiusFull))
            .background(colors.bgLayer3)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = colors.labelSecondary, fontSize = 13.sp),
        )
    }
}
