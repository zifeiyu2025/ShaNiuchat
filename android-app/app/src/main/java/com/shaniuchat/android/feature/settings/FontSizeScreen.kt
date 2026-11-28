package com.shaniuchat.android.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.design.component.DsTopBar
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 字体大小页。
 *
 * 官方形态（真机实测）：右上「预览文字大小」胶囊 + 两段说明 + 中间大片预览区 +
 * 底部「跟随系统」开关卡片 + 卡片下方一条**离散档位滑块**（两端小/大 A，中间标「标准」，
 * 7 个刻度，手柄是白色圆钮）。
 *
 * 实现上通过覆盖 `LocalDensity.fontScale` 生效，所有 sp 单位自动缩放。
 */
@Composable
fun FontSizeScreen(
    fontScale: Float,
    followSystem: Boolean,
    onScaleChange: (Float) -> Unit,
    onFollowSystemChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = LocalChatColors.current
    val density = LocalDensity.current

    var preview by remember { mutableStateOf(false) }
    var draftScale by remember { mutableFloatStateOf(fontScale) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgBase)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        DsTopBar(title = strings.settingsItemFontSize, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(colors.bgLayer2)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { preview = !preview }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    BasicText(
                        text = strings.fontSizePreview,
                        style = TextStyle(
                            color = colors.brandText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }

            BasicText(
                text = strings.fontSizeHint,
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 12.dp),
                style = TextStyle(color = colors.labelPrimary, fontSize = 15.sp),
            )
            BasicText(
                text = strings.fontSizeFeedback,
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 14.dp),
                style = TextStyle(color = colors.labelPrimary, fontSize = 15.sp),
            )

            // 预览区：用不同字号展示同一段文字
            if (preview) {
                Spacer(Modifier.height(24.dp))
                Column(modifier = Modifier.padding(horizontal = 22.dp)) {
                    listOf(13f, 15f, 17f, 20f).forEach { size ->
                        BasicText(
                            text = strings.fontSizePreview,
                            style = TextStyle(color = colors.labelPrimary, fontSize = size.sp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }

        // 底部：「跟随系统」开关 + 离散档位滑块
        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = strings.fontSizeFollowSystem,
                    style = TextStyle(color = colors.labelPrimary, fontSize = 16.sp),
                )
                Spacer(Modifier.weight(1f))
                FontSizeSwitch(
                    checked = followSystem,
                    onCheckedChange = {
                        onFollowSystemChange(it)
                        if (!it) onScaleChange(draftScale)
                    },
                )
            }

            // 档位标签
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = "A",
                    style = TextStyle(color = colors.labelSecondary, fontSize = 15.sp),
                )
                Spacer(Modifier.weight(1f))
                BasicText(
                    text = strings.fontSizeStandard,
                    style = TextStyle(color = colors.labelSecondary, fontSize = 15.sp),
                )
                Spacer(Modifier.weight(1f))
                BasicText(
                    text = "A",
                    style = TextStyle(color = colors.labelSecondary, fontSize = 21.sp),
                )
            }

            FontSizeSlider(
                value = draftScale,
                enabled = !followSystem,
                onValueChange = {
                    draftScale = it
                    onScaleChange(it)
                },
            )
        }
    }
}

/** 7 档缩放：中间为标准（1.0），两端约 0.85 ~ 1.3 */
private val FONT_SCALES = floatArrayOf(0.85f, 0.925f, 1f, 1.075f, 1.15f, 1.225f, 1.3f)

/**
 * 离散档位滑块。
 *
 * 官方形态：细轨道 + 若干短刻度 + 白色圆钮手柄，当前档位的手柄略大。
 */
@Composable
private fun FontSizeSlider(
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val colors = LocalChatColors.current
    val density = LocalDensity.current
    val count = FONT_SCALES.size

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(with(density) { 44.dp.toPx().toDp() })
            .padding(horizontal = 26.dp)
            .pointerInput(count, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    // 刻度在节点内均分，命中位置按最近刻度取档
                    val step = size.width.toFloat() / (count - 1)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val x = change.position.x.coerceIn(0f, size.width.toFloat())
                        val index = (x / step).toInt().coerceIn(0, count - 1)
                        onValueChange(FONT_SCALES[index])
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackY = size.height / 2f
            val startX = 0f
            val endX = size.width
            drawLine(
                color = colors.labelTertiary,
                start = Offset(startX, trackY),
                end = Offset(endX, trackY),
                strokeWidth = 1.dp.toPx(),
            )
            for (i in 0 until count) {
                val x = startX + (endX - startX) * i / (count - 1)
                drawLine(
                    color = colors.labelTertiary,
                    start = Offset(x, trackY - 7.dp.toPx()),
                    end = Offset(x, trackY + 7.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            val currentIndex = nearestIndex(value)
            val knobX = startX + (endX - startX) * currentIndex / (count - 1)
            drawCircle(
                color = if (enabled) Color.White else colors.bgLayer3,
                radius = 11.dp.toPx(),
                center = Offset(knobX, trackY),
            )
            drawCircle(
                color = colors.labelTertiary,
                radius = 11.dp.toPx(),
                center = Offset(knobX, trackY),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

private fun nearestIndex(value: Float): Int {
    var best = 0
    var bestDiff = Float.MAX_VALUE
    FONT_SCALES.forEachIndexed { index, scale ->
        val diff = kotlin.math.abs(scale - value)
        if (diff < bestDiff) {
            bestDiff = diff
            best = index
        }
    }
    return best
}

/** 「跟随系统」开关：绿色圆角滑块 */
@Composable
private fun FontSizeSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val track = Color(0xFF34C759)
    val off = Color(0xFF3A3A3C)
    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(if (checked) track else off)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onCheckedChange(!checked) },
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}
