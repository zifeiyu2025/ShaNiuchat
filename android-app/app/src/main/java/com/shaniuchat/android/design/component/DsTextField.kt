package com.shaniuchat.android.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 自绘输入框。
 *
 * 焦点态边框切换为主色，与 Web 端的 input 焦点样式一致；
 * 密码模式提供明暗切换，避免长 Key 输入时无法核对。
 */
@Composable
fun DsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    password: Boolean = false,
    singleLine: Boolean = true,
    minHeight: Dp = ChatDimens.controlL,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    showPaste: Boolean = false,
    pasteContentDescription: String = "粘贴",
) {
    val colors = LocalChatColors.current
    val clipboard = LocalClipboardManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var revealed by rememberSaveable { mutableStateOf(!password) }

    val borderColor = when {
        isError -> colors.stateErrorPrimary
        focused -> colors.brandPrimary
        else -> colors.borderL2
    }

    val visualTransformation: VisualTransformation =
        if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = minHeight)
            .background(colors.inputMajor, RoundedCornerShape(ChatDimens.radiusSm))
            .border(
                width = if (focused) 1.5.dp else ChatDimens.hairline,
                color = borderColor,
                shape = RoundedCornerShape(ChatDimens.radiusSm),
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                BasicText(
                    text = placeholder,
                    style = TextStyle(
                        color = colors.labelCaption,
                        fontSize = 14.sp,
                    ),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                singleLine = singleLine,
                textStyle = TextStyle(
                    color = if (enabled) colors.labelPrimary else colors.labelTertiary,
                    fontSize = 14.sp,
                ),
                cursorBrush = SolidColor(colors.brandPrimary),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                interactionSource = interactionSource,
            )
        }

        if (showPaste) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .semantics { contentDescription = pasteContentDescription }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = enabled,
                    ) {
                        // 从系统剪贴板取文本，去掉首尾空白后整体替换
                        val text = clipboard.getText()?.text?.trim().orEmpty()
                        if (text.isNotEmpty()) onValueChange(text)
                    },
                contentAlignment = Alignment.Center,
            ) {
                PasteIcon(tint = colors.labelTertiary)
            }
        }

        if (password) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { revealed = !revealed },
                contentAlignment = Alignment.Center,
            ) {
                EyeIcon(
                    visible = revealed,
                    tint = colors.labelTertiary,
                )
            }
        }
    }
}

/** 自绘「眼睛」图标：椭圆轮廓 + 瞳孔，隐藏态叠加斜线 */
@Composable
private fun EyeIcon(visible: Boolean, tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val stroke = 1.4.dp.toPx()
        val w = size.width
        val h = size.height
        // 眼眶
        drawOval(
            color = tint,
            topLeft = Offset(w * 0.04f, h * 0.26f),
            size = Size(w * 0.92f, h * 0.48f),
            style = Stroke(width = stroke),
        )
        if (visible) {
            drawCircle(
                color = tint,
                radius = w * 0.13f,
                center = Offset(w / 2, h / 2),
            )
        } else {
            rotate(-30f) {
                drawLine(
                    color = tint,
                    start = Offset(w * 0.18f, h * 0.18f),
                    end = Offset(w * 0.82f, h * 0.82f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** 自绘「粘贴」图标：剪贴板外框 + 顶部夹子 */
@Composable
private fun PasteIcon(tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val stroke = 1.4.dp.toPx()
        val w = size.width
        val h = size.height
        // 剪贴板外框
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.19f, h * 0.20f),
            size = Size(w * 0.62f, h * 0.68f),
            cornerRadius = CornerRadius(w * 0.09f),
            style = Stroke(width = stroke),
        )
        // 顶部夹子
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.37f, h * 0.09f),
            size = Size(w * 0.26f, h * 0.15f),
            cornerRadius = CornerRadius(w * 0.05f),
            style = Stroke(width = stroke),
        )
    }
}

/** 表单字段的通用标签 + 输入区容器 */
@Composable
fun DsFormField(
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = LocalChatColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        BasicText(
            text = label,
            style = TextStyle(
                color = colors.labelPrimary,
                fontSize = 14.sp,
            ),
        )
        Spacer(Modifier.height(ChatDimens.spaceSm))
        content()
        if (hint != null) {
            Spacer(Modifier.height(ChatDimens.spaceXs))
            BasicText(
                text = hint,
                style = TextStyle(
                    color = colors.labelTertiary,
                    fontSize = 12.sp,
                ),
            )
        }
    }
}
