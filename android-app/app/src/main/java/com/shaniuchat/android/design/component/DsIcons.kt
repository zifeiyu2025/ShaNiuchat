package com.shaniuchat.android.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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

/** 设置入口：三条滑轨 + 圆点（tune 造型，比齿轮在小尺寸下更易辨识） */@Composable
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

/** 地球（语言） */
@Composable
fun GlobeIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        val r = w * 0.40f
        val c = Offset(w / 2, h / 2)
        drawCircle(color = tint, radius = r, center = c, style = Stroke(stroke))
        // 赤道
        drawLine(
            color = tint,
            start = Offset(c.x - r, c.y),
            end = Offset(c.x + r, c.y),
            strokeWidth = stroke,
        )
        // 经线
        drawOval(
            color = tint,
            topLeft = Offset(c.x - r * 0.48f, c.y - r),
            size = Size(r * 0.96f, r * 2),
            style = Stroke(stroke),
        )
    }
}

/** 太阳（外观） */
@Composable
fun SunIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        val c = Offset(w / 2, h / 2)
        drawCircle(color = tint, radius = w * 0.21f, center = c, style = Stroke(stroke))
        repeat(8) { i ->
            val a = Math.toRadians((i * 45).toDouble())
            val cos = Math.cos(a).toFloat()
            val sin = Math.sin(a).toFloat()
            drawLine(
                color = tint,
                start = Offset(c.x + cos * w * 0.31f, c.y + sin * w * 0.31f),
                end = Offset(c.x + cos * w * 0.43f, c.y + sin * w * 0.43f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** 钥匙（API Key） */
@Composable
fun KeyIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        val r = w * 0.15f
        val center = Offset(w * 0.30f, h * 0.50f)
        drawCircle(color = tint, radius = r, center = center, style = Stroke(stroke))
        drawLine(
            color = tint,
            start = Offset(center.x + r, center.y),
            end = Offset(w * 0.84f, center.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.70f, center.y),
            end = Offset(w * 0.70f, center.y + h * 0.15f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.82f, center.y),
            end = Offset(w * 0.82f, center.y + h * 0.20f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 信息（版本） */
@Composable
fun InfoIcon(tint: Color, modifier: Modifier = Modifier) {    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        val c = Offset(w / 2, h / 2)
        val r = w * 0.40f
        drawCircle(color = tint, radius = r, center = c, style = Stroke(stroke))
        drawCircle(color = tint, radius = stroke * 0.62f, center = Offset(c.x, c.y - r * 0.42f))
        drawLine(
            color = tint,
            start = Offset(c.x, c.y - r * 0.08f),
            end = Offset(c.x, c.y + r * 0.48f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 放大镜（搜索框） */
@Composable
fun SearchIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        val r = w * 0.30f
        val c = Offset(w * 0.42f, h * 0.42f)
        drawCircle(color = tint, radius = r, center = c, style = Stroke(stroke))
        drawLine(
            color = tint,
            start = Offset(c.x + r * 0.72f, c.y + r * 0.72f),
            end = Offset(w * 0.90f, h * 0.90f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 汉堡菜单（打开侧边栏） */
@Composable
fun MenuIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.7.dp.toPx()
        listOf(0.28f, 0.50f, 0.72f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(w * 0.16f, h * y),
                end = Offset(w * 0.84f, h * y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** 加号（开启新对话） */
@Composable
fun PlusIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.20f),
            end = Offset(w * 0.5f, h * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.20f, h * 0.5f),
            end = Offset(w * 0.80f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 更多（三个点） */
@Composable
fun MoreIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val r = 1.6.dp.toPx()
        listOf(0.26f, 0.5f, 0.74f).forEach { x ->
            drawCircle(color = tint, radius = r, center = Offset(w * x, h * 0.5f))
        }
    }
}

/** 铅笔（重命名） */
@Composable
fun PencilIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        // 笔身
        drawLine(
            color = tint,
            start = Offset(w * 0.20f, h * 0.80f),
            end = Offset(w * 0.72f, h * 0.28f),
            strokeWidth = stroke * 1.6f,
            cap = StrokeCap.Round,
        )
        // 笔尖
        drawLine(
            color = tint,
            start = Offset(w * 0.20f, h * 0.80f),
            end = Offset(w * 0.34f, h * 0.74f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // 笔头横线
        drawLine(
            color = tint,
            start = Offset(w * 0.60f, h * 0.22f),
            end = Offset(w * 0.78f, h * 0.40f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 图钉（置顶） */
@Composable
fun PinIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        // 三角钉身
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.78f, h * 0.52f)
            lineTo(w * 0.22f, h * 0.52f)
            close()
        }
        drawPath(path, color = tint, style = Stroke(stroke, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        // 针脚
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.52f),
            end = Offset(w * 0.50f, h * 0.90f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 多选（勾选框叠层） */
@Composable
fun MultiSelectIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.4.dp.toPx()
        // 后层框
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.30f, h * 0.10f),
            size = Size(w * 0.58f, h * 0.58f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
            style = Stroke(stroke),
        )
        // 前层框
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.10f, h * 0.32f),
            size = Size(w * 0.58f, h * 0.58f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
            style = Stroke(stroke),
        )
        // 勾
        drawLine(
            color = tint,
            start = Offset(w * 0.24f, h * 0.60f),
            end = Offset(w * 0.36f, h * 0.72f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.36f, h * 0.72f),
            end = Offset(w * 0.56f, h * 0.46f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 垃圾桶（删除） */
@Composable
fun TrashIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.4.dp.toPx()
        // 盖子
        drawLine(
            color = tint,
            start = Offset(w * 0.16f, h * 0.26f),
            end = Offset(w * 0.84f, h * 0.26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // 提手
        drawLine(
            color = tint,
            start = Offset(w * 0.38f, h * 0.26f),
            end = Offset(w * 0.38f, h * 0.14f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.38f, h * 0.14f),
            end = Offset(w * 0.62f, h * 0.14f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.62f, h * 0.14f),
            end = Offset(w * 0.62f, h * 0.26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // 桶身
        drawLine(
            color = tint,
            start = Offset(w * 0.24f, h * 0.26f),
            end = Offset(w * 0.30f, h * 0.86f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.76f, h * 0.26f),
            end = Offset(w * 0.70f, h * 0.86f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.30f, h * 0.86f),
            end = Offset(w * 0.70f, h * 0.86f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
