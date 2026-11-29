package com.shaniuchat.android.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.shaniuchat.android.core.i18n.Strings
import com.shaniuchat.android.data.remote.ApiFailure
import com.shaniuchat.android.design.component.DsButton
import com.shaniuchat.android.design.component.DsButtonSize
import com.shaniuchat.android.design.component.DsButtonVariant
import com.shaniuchat.android.design.component.DsTextField
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

/** API Key 编辑弹窗：官方 App 无此页（其为账号登录），按同一套视觉规范自绘 */
@Composable
fun ApiKeyDialog(
    strings: Strings,
    value: String,
    onValueChange: (String) -> Unit,
    verifying: Boolean,
    failure: ApiFailure?,
    hasApiKey: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalChatColors.current

    Dialog(onDismissRequest = { if (!verifying) onDismiss() }) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .clip(RoundedCornerShape(ChatDimens.radiusLg))
                .background(colors.bgLayer3)
                .padding(20.dp),
        ) {
            BasicText(
                text = "API Key",
                style = TextStyle(
                    color = colors.labelPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )

            Spacer(Modifier.height(ChatDimens.spaceSm))

            BasicText(
                text = if (hasApiKey) strings.apiKeyEdit else strings.apiKeyStart,
                style = TextStyle(
                    color = colors.labelTertiary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                ),
            )

            Spacer(Modifier.height(ChatDimens.spaceLg))

            DsTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = strings.apiKeyPlaceholder,
                password = true,
                enabled = !verifying,
                isError = failure != null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                showPaste = true,
                pasteContentDescription = strings.paste,
            )

            if (failure != null) {
                Spacer(Modifier.height(ChatDimens.spaceSm))
                BasicText(
                    text = failureText(failure, strings),
                    style = TextStyle(
                        color = colors.stateErrorPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    ),
                )
            }

            Spacer(Modifier.height(ChatDimens.spaceXl))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChatDimens.spaceSm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DsButton(
                    text = strings.cancel,
                    onClick = onDismiss,
                    variant = DsButtonVariant.Ghost,
                    size = DsButtonSize.Medium,
                    enabled = !verifying,
                )
                DsButton(
                    text = strings.save,
                    onClick = onSave,
                    size = DsButtonSize.Medium,
                    enabled = value.isNotBlank(),
                    loading = verifying,
                )
            }
        }
    }
}

internal fun failureText(failure: ApiFailure, strings: Strings): String = when (failure) {
    ApiFailure.InvalidKey -> strings.apiKeyInvalid
    ApiFailure.InsufficientBalance -> strings.insufficientBalance
    ApiFailure.RateLimited -> strings.rateLimited
    ApiFailure.PayloadTooLarge -> strings.unknownError
    is ApiFailure.ServerBusy -> strings.completionServerBusyToast
    is ApiFailure.Network -> strings.commonNetworkErrorToast
    is ApiFailure.Protocol -> strings.apiKeyVerificationFailed(failure.detail)
    is ApiFailure.Stream -> strings.unknownError
    ApiFailure.Interrupted -> strings.commonNetworkErrorToast
}
