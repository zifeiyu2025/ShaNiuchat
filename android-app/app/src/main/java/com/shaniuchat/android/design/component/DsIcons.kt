package com.shaniuchat.android.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * 自绘图标集。
 *
 * 不引入 material-icons-extended（体积大且风格与官方不符），
 * 少量必需图标用 Canvas 直接绘制，线条风格可控。
 */

/** 返回箭头 */
@Composable
fun BackArrowIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(w * 0.62f, h * 0.16f),
            end = Offset(w * 0.30f, h * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.30f, h * 0.50f),
            end = Offset(w * 0.62f, h * 0.84f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 对勾 */
@Composable
fun CheckIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(w * 0.18f, h * 0.52f),
            end = Offset(w * 0.42f, h * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.42f, h * 0.76f),
            end = Offset(w * 0.84f, h * 0.26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 设置入口：三条滑轨 + 圆点（tune 造型，比齿轮在小尺寸下更易辨识） */
@Composable
fun SettingsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        val knob = 2.4.dp.toPx()

        // (y 比例, 圆点 x 比例)
        listOf(0.26f to 0.62f, 0.50f to 0.36f, 0.74f to 0.56f).forEach { (yRatio, knobRatio) ->
            val y = h * yRatio
            drawLine(
                color = tint,
                start = Offset(w * 0.10f, y),
                end = Offset(w * 0.90f, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = tint,
                radius = knob,
                center = Offset(w * knobRatio, y),
            )
        }
    }
}
