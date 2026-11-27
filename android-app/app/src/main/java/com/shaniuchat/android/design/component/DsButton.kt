package com.shaniuchat.android.design.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

enum class DsButtonVariant { Primary, Ghost, Text }

enum class DsButtonSize(val height: Dp, val fontSize: Int) {
    Large(ChatDimens.controlXl, 16),
    Medium(ChatDimens.controlL, 14),
    Small(ChatDimens.controlS, 13),
}

/** 自绘加载指示器，避免依赖 Material 的 CircularProgressIndicator */
@Composable
fun DsSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    color: Color = LocalChatColors.current.labelPrimaryForeground,
    strokeWidth: Dp = 1.5.dp,
) {
    val transition = rememberInfiniteTransition(label = "ds-spinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ds-spinner-angle",
    )

    Canvas(modifier.size(size)) {
        rotate(angle) {
            val stroke = strokeWidth.toPx()
            drawArc(
                color = color,
                startAngle = 0f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * 自绘按钮。
 *
 * 按压反馈用背景色变化而非 ripple：官方 App 的交互反馈克制，
 * 且自绘可完全控制圆角、高度与明暗两套配色。
 */
@Composable
fun DsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: DsButtonVariant = DsButtonVariant.Primary,
    size: DsButtonSize = DsButtonSize.Medium,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = LocalChatColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val container: Color = when (variant) {
        DsButtonVariant.Primary -> when {
            !enabled -> colors.brandPrimary.copy(alpha = 0.4f)
            pressed -> colors.buttonPrimaryHover
            else -> colors.buttonPrimaryFill
        }
        DsButtonVariant.Ghost -> when {
            !enabled -> colors.interactiveBgHover.copy(alpha = 0.3f)
            pressed -> colors.interactiveBgActive
            else -> Color.Transparent
        }
        DsButtonVariant.Text -> if (pressed) colors.interactiveBgHover else Color.Transparent
    }

    val content: Color = when (variant) {
        DsButtonVariant.Primary -> colors.labelPrimaryForeground
        DsButtonVariant.Ghost -> if (enabled) colors.labelPrimary else colors.labelTertiary
        DsButtonVariant.Text -> if (enabled) colors.brandText else colors.labelTertiary
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = size.height)
            .clip(RoundedCornerShape(ChatDimens.radiusSm))
            .background(container, RoundedCornerShape(ChatDimens.radiusSm))
            .then(
                if (variant == DsButtonVariant.Ghost) {
                    Modifier.border(
                        width = ChatDimens.hairline,
                        color = colors.borderL2,
                        shape = RoundedCornerShape(ChatDimens.radiusSm),
                    )
                } else {
                    Modifier
                },
            )
            .clickable(
                enabled = enabled && !loading,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = if (size == DsButtonSize.Small) 12.dp else 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            DsSpinner(size = 16.dp, color = content)
        } else {
            BasicText(
                text = text,
                style = TextStyle(
                    color = content,
                    fontSize = size.fontSize.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
