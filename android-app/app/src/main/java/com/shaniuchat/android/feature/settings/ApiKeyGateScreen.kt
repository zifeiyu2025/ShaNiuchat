package com.shaniuchat.android.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.design.component.DsButton
import com.shaniuchat.android.design.component.DsButtonSize
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.component.DsTextField
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 启动门槛页（本应用的「登录页」）。
 *
 * 官方 App 启动先见登录页，登录后才进主界面；本应用没有账号体系，
 * 与之对位的是 API Key：未配置 Key 时启动进此页，校验通过才放行主界面。
 * 形态对齐官方登录页的重心布局：鲸鱼 Logo + 标题 + 输入框 + 全宽主按钮。
 */
@Composable
fun ApiKeyGateScreen(
    onDone: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val failure = viewModel.failure

    // 校验通过即放行（Key 写入后 hasApiKey 翻转，这里直接响应导航）
    LaunchedEffect(settings.hasApiKey) {
        if (settings.hasApiKey) onDone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.chatFill)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DsIcon(
                vector = OfficialIcons.Whale,
                tint = colors.brandPrimary,
                modifier = Modifier.size(width = 58.dp, height = 43.dp),
            )
            Spacer(Modifier.height(24.dp))
            BasicText(
                text = strings.appName,
                style = TextStyle(
                    color = colors.labelPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = strings.apiKeyStart,
                style = TextStyle(color = colors.labelTertiary, fontSize = 14.sp),
            )
            Spacer(Modifier.height(32.dp))

            DsTextField(
                value = viewModel.apiKeyInput,
                onValueChange = viewModel::onApiKeyChange,
                placeholder = strings.apiKeyPlaceholder,
                password = true,
                enabled = !viewModel.verifying,
                isError = failure != null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                showPaste = true,
                pasteContentDescription = strings.paste,
            )

            if (failure != null) {
                Spacer(Modifier.height(8.dp))
                BasicText(
                    text = failureText(failure, strings),
                    style = TextStyle(
                        color = colors.stateErrorPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(24.dp))
            DsButton(
                text = strings.gateStartButton,
                onClick = viewModel::saveApiKey,
                size = DsButtonSize.Large,
                enabled = viewModel.apiKeyInput.isNotBlank(),
                loading = viewModel.verifying,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
