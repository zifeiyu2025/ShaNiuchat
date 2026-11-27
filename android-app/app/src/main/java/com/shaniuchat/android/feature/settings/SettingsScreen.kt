package com.shaniuchat.android.feature.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shaniuchat.android.BuildConfig
import com.shaniuchat.android.core.i18n.AppLocale
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.Strings
import com.shaniuchat.android.data.remote.ApiFailure
import com.shaniuchat.android.design.component.BackArrowIcon
import com.shaniuchat.android.design.component.DsButton
import com.shaniuchat.android.design.component.DsButtonSize
import com.shaniuchat.android.design.component.DsButtonVariant
import com.shaniuchat.android.design.component.DsSectionTitle
import com.shaniuchat.android.design.component.DsSegmented
import com.shaniuchat.android.design.component.DsTextField
import com.shaniuchat.android.design.component.DsToastHost
import com.shaniuchat.android.design.component.rememberDsToastState
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.design.theme.LocalChatTypography
import com.shaniuchat.android.design.theme.ThemeMode

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val strings = LocalStrings.current
    val colors = LocalChatColors.current
    val typography = LocalChatTypography.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val toast = rememberDsToastState()

    LaunchedEffect(viewModel.savedTick) {
        if (viewModel.savedTick > 0) toast.show(strings.apiKeySaved)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // 顶部栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = ChatDimens.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    BackArrowIcon(tint = colors.labelPrimary)
                }
                Spacer(Modifier.width(ChatDimens.spaceXs))
                BasicText(
                    text = strings.settings,
                    style = TextStyle(
                        color = colors.labelPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                DsSectionTitle(strings.settingDialogAsideGeneralOptionLabel)

                DsOptionGroup(label = strings.avatarMenuSettingsDialogThemeItemLabel) {
                    DsSegmented(
                        options = listOf(
                            ThemeMode.SYSTEM to strings.avatarMenuSettingsDialogThemeSelectSystemOption,
                            ThemeMode.LIGHT to strings.avatarMenuSettingsDialogThemeSelectLightOption,
                            ThemeMode.DARK to strings.avatarMenuSettingsDialogThemeSelectDarkOption,
                        ),
                        selected = settings.themeMode,
                        onSelect = viewModel::setThemeMode,
                    )
                }

                DsOptionGroup(label = strings.settingsLocalePreference) {
                    DsSegmented(
                        options = listOf(
                            AppLocale.ZH_CN to strings.settingsLocaleZhCN,
                            AppLocale.EN_US to strings.settingsLocaleEnUS,
                        ),
                        selected = settings.locale,
                        onSelect = viewModel::setLocale,
                    )
                }

                DsSectionTitle("API Key")

                Column(modifier = Modifier.padding(horizontal = ChatDimens.pageHorizontal)) {
                    DsTextField(
                        value = viewModel.apiKeyInput,
                        onValueChange = viewModel::onApiKeyChange,
                        placeholder = strings.apiKeyPlaceholder,
                        password = true,
                        isError = viewModel.failure != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                    )

                    Spacer(Modifier.height(ChatDimens.spaceMd))

                    DsButton(
                        text = strings.save,
                        onClick = viewModel::saveApiKey,
                        enabled = viewModel.apiKeyInput.isNotBlank(),
                        loading = viewModel.verifying,
                        size = DsButtonSize.Medium,
                    )

                    Spacer(Modifier.height(ChatDimens.spaceSm))

                    val status = when {
                        viewModel.verifying -> strings.apiKeyVerifying to colors.labelTertiary
                        viewModel.failure != null ->
                            failureText(viewModel.failure!!, strings) to colors.stateErrorPrimary
                        settings.hasApiKey -> strings.apiKeySaved to colors.labelTertiary
                        else -> strings.apiKeyStart to colors.labelTertiary
                    }

                    BasicText(
                        text = status.first,
                        style = TextStyle(
                            color = status.second,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        ),
                    )
                }

                Spacer(Modifier.height(ChatDimens.spaceHuge))

                BasicText(
                    text = "v${BuildConfig.VERSION_NAME}",
                    modifier = Modifier.padding(horizontal = ChatDimens.pageHorizontal),
                    style = typography.caption.copy(color = colors.labelCaption),
                )

                Spacer(Modifier.height(ChatDimens.spaceHuge))
            }
        }

        DsToastHost(
            state = toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp),
        )
    }
}

@Composable
private fun DsOptionGroup(
    label: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalChatColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ChatDimens.pageHorizontal,
                vertical = ChatDimens.spaceSm,
            ),
        verticalArrangement = Arrangement.spacedBy(ChatDimens.spaceSm),
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = colors.labelPrimary,
                fontSize = 15.sp,
            ),
        )
        content()
    }
}

private fun failureText(failure: ApiFailure, strings: Strings): String = when (failure) {
    ApiFailure.InvalidKey -> strings.apiKeyInvalid
    ApiFailure.InsufficientBalance -> strings.insufficientBalance
    ApiFailure.RateLimited -> strings.rateLimited
    ApiFailure.PayloadTooLarge -> strings.unknownError
    is ApiFailure.ServerBusy -> strings.completionServerBusyToast
    is ApiFailure.Network -> strings.commonNetworkErrorToast
    is ApiFailure.Protocol -> strings.apiKeyVerificationFailed(failure.detail)
}
