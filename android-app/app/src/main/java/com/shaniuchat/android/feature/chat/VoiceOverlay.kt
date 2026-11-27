package com.shaniuchat.android.feature.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.core.audio.AudioRecorder
import com.shaniuchat.android.core.i18n.LocalStrings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// ---------------------------------------------------------------------------
// 语音浮层视觉常量
//
// 取自官方 App 2.10.0 真机实测（1156x2510 @480dpi，density 3）：
//   光晕最亮处   #3670F1   (54,112,241)
//   波形/文字色  #D4E2FB   (212,226,251)
//   取消态光晕   #7C3E3C   (124,62,60)
//   取消态波形   #D56561   (213,101,97)
//   波形条       宽 222dp / 高 26dp，条宽 1.7dp，中心距 5.5dp
//   波形中心距屏幕底 96dp；光晕是一段以波形中心为圆心、半径 236dp 的圆弧
//
// 官方用 AGSL shader（res/02.agsl，iOS MR 613 移植版）画这团光，
// 这里是等价的 Compose 近似：圆弧裁切 + 径向渐变。
// ---------------------------------------------------------------------------
internal val VoiceFocusGlow = Color(0xFF3670F1)
internal val VoiceCancelGlow = Color(0xFF8A4441)
internal val VoiceFocusMark = Color(0xFFD4E2FB)
internal val VoiceCancelMark = Color(0xFFD56561)
internal val VoiceGlowRadius = 236.dp
internal val VoiceWashHeight = 303.dp
internal val VoiceHaloLayerHeight = 370.dp
internal val VoiceWaveformCenterFromBottom = 96.dp
internal val VoiceWaveformBottomPadding = 83.dp
internal val VoiceWaveformWidth = 222.dp
internal val VoiceWaveformHeight = 26.dp

/**
 * 录音浮层。
 *
 * 官方形态（真机 1156x2510 实测）：屏幕底部铺一片蓝色光晕，光晕中心横着一排实时波形，
 * 波形上方一行提示文字。聊天页本身不被遮罩盖住，光晕是叠加渲染上去的。
 *
 * 光晕上边界是一段圆弧——圆心正好落在波形条上，所以中间亮、两侧暗。
 * 上滑到取消区时，光晕、波形、文字整体转红。
 *
 * 浮层挂在窗口最外层（不随安全区收缩），这样底部能一直铺到屏幕边缘。
 */
@Composable
internal fun VoiceOverlay(
    status: VoiceStatus,
    levels: List<Float>,
    seconds: Int,
    swipeToCancel: Boolean,
) {
    val strings = LocalStrings.current

    val remaining = AudioRecorder.MAX_SECONDS - seconds
    val label = when {
        status == VoiceStatus.RECOGNIZING -> strings.recognizingLabel
        swipeToCancel -> strings.recordSwipedUpLabel
        remaining <= 10 -> strings.recordRemainingSeconds(remaining)
        else -> strings.recordingLabel
    }
    val cancel = swipeToCancel && status == VoiceStatus.RECORDING
    val mark = if (cancel) VoiceCancelMark else VoiceFocusMark

    Box(Modifier.fillMaxSize()) {
        // 光晕：底部铺色（横向均匀）+ 横向亮带（中间亮、两侧暗）
        // 亮带是二维函数（强度随高度变化），用离屏层做横向遮罩一次成型，
        // 避免逐条绘制留下的阶梯。
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = if (cancel) cancelWashStops else focusWashStops,
                    startY = size.height - VoiceWashHeight.toPx(),
                    endY = size.height,
                ),
            )
        }
        if (!cancel) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(VoiceHaloLayerHeight)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colorStops = Array<Pair<Float, Color>>(focusHaloAlpha.size) { i ->
                                    val (f, a) = focusHaloAlpha[i]
                                    f to Color.White.copy(alpha = a)
                                },
                                startX = 0f,
                                endX = size.width,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                val localCenterY = size.height - (VoiceHaloLayerHeight - VoiceWaveformCenterFromBottom).toPx()
                drawPath(
                    path = voiceGlowPath(
                        width = size.width,
                        height = size.height,
                        centerY = localCenterY,
                        radius = VoiceGlowRadius.toPx(),
                    ),
                    brush = Brush.verticalGradient(
                        colorStops = focusHaloStops,
                        startY = size.height - VoiceWashHeight.toPx(),
                        endY = size.height,
                    ),
                )
            }
        }

        // 波形 + 提示文字，底部对齐
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = VoiceWaveformBottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                text = label,
                style = TextStyle(color = mark, fontSize = 13.sp),
            )
            Spacer(Modifier.height(46.dp))
            VoiceWaveform(levels = levels, mark = mark)
        }
    }
}

/**
 * 录音波形：横排细竖条，以中线为轴上下对称。
 *
 * 官方实测：约 40 根，条宽约 1.7dp，中心距约 5.5dp，整体宽约 222dp。
 */
@Composable
private fun VoiceWaveform(levels: List<Float>, mark: Color) {
    Canvas(
        modifier = Modifier
            .width(VoiceWaveformWidth)
            .height(VoiceWaveformHeight),
    ) {
        val count = 40
        val barWidth = 1.7.dp.toPx()
        val step = size.width / count
        val centerY = size.height / 2f
        val maxHalf = size.height / 2f
        for (i in 0 until count) {
            val value = levels.getOrNull(levels.size - count + i) ?: 0f
            val half = (maxHalf * value.coerceIn(0.08f, 1f)).coerceAtLeast(1.dp.toPx())
            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                color = mark,
                topLeft = Offset(x, centerY - half),
                size = Size(barWidth, half * 2),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

/**
 * 光晕区域的上边界：以波形条为圆心的圆弧（中间高、两侧低）。
 */
/**
 * wash 层色标：色值取自官方光晕左右边缘（无高光叠加）的实测值。
 * 距屏幕底 270dp 处几乎与背景同色，底部是饱和的品牌蓝 / 取消红。
 */
private val focusWashStops = arrayOf(
    0.000f to Color(0xFF0E0E0E),
    0.109f to Color(0xFF101217),
    0.218f to Color(0xFF111A29),
    0.330f to Color(0xFF1A2C4F),
    0.439f to Color(0xFF26437D),
    0.548f to Color(0xFF355AA3),
    0.660f to Color(0xFF3D65B5),
    0.769f to Color(0xFF3C66B9),
    0.878f to Color(0xFF3C66BD),
    1.000f to Color(0xFF3C67BD),
)

private val cancelWashStops = arrayOf(
    0.000f to Color(0xFF0E0E0E),
    0.109f to Color(0xFF141111),
    0.218f to Color(0xFF201615),
    0.330f to Color(0xFF311C1C),
    0.439f to Color(0xFF442524),
    0.548f to Color(0xFF572D2B),
    0.660f to Color(0xFF6B3634),
    0.769f to Color(0xFF80403D),
    0.878f to Color(0xFF894341),
    1.000f to Color(0xFF894341),
)

/**
 * 亮带色标：按「距屏幕底的比例」排列，0 = 距底最远，1 = 屏幕底边。
 * 取自官方光晕中轴的实测像素。
 */
private val focusHaloStops = arrayOf(
    0.000f to Color(0xFF10151E),
    0.109f to Color(0xFF162543),
    0.218f to Color(0xFF24427F),
    0.330f to Color(0xFF3963B7),
    0.439f to Color(0xFF3B6CD2),
    0.548f to Color(0xFF346DEA),
    0.660f to Color(0xFF3670F0),
    0.769f to Color(0xFF356EEE),
    0.878f to Color(0xFF386EE1),
    1.000f to Color(0xFF4271D2),
)

/** 亮带的横向强度：中间 1，两侧渐隐到 0（取自官方 y=1900 行的横向实测） */
private val focusHaloAlpha = arrayOf(
    0.00f to 0f,
    0.09f to 0.26f,
    0.17f to 0.51f,
    0.26f to 0.76f,
    0.35f to 0.91f,
    0.43f to 0.98f,
    0.50f to 1f,
    0.61f to 0.95f,
    0.69f to 0.85f,
    0.78f to 0.67f,
    0.86f to 0.44f,
    0.95f to 0.16f,
    1.00f to 0f,
)

private fun voiceGlowPath(width: Float, height: Float, centerY: Float, radius: Float): Path {
    val path = Path()
    val steps = 64
    for (i in 0..steps) {
        val x = width * i / steps
        val dx = x - width / 2f
        val y = centerY - sqrt(max(radius * radius - dx * dx, 0f))
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.lineTo(width, height)
    path.lineTo(0f, height)
    path.close()
    return path
}
