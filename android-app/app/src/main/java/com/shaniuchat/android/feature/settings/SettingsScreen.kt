package com.shaniuchat.android.feature.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shaniuchat.android.BuildConfig
import com.shaniuchat.android.R
import com.shaniuchat.android.core.i18n.AppLocale
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.Strings
import com.shaniuchat.android.data.remote.TtsApi
import com.shaniuchat.android.design.component.DsIcon
import com.shaniuchat.android.design.component.DsPickerSheet
import com.shaniuchat.android.design.component.DsSettingsGroup
import com.shaniuchat.android.design.component.DsSettingsRow
import com.shaniuchat.android.design.component.DsToastHost
import com.shaniuchat.android.design.component.DsTopBar
import com.shaniuchat.android.design.component.KeyIcon
import com.shaniuchat.android.design.component.rememberDsToastState
import com.shaniuchat.android.design.icon.OfficialIcons
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.design.theme.LocalIsDarkTheme
import com.shaniuchat.android.design.theme.ThemeMode

private enum class PickerKind { None, Locale, Theme, Voice }

/**
 * 设置页。
 *
 * 结构与视觉对齐官方 App 实测（卡片分组 + 行内右侧值 + 箭头 + 居中标题 +
 * 圆形返回按钮 + 底部单选面板），而非 chat-demo 的 Web 版形态。
 * 「API Key」为客户端特有（官方是账号登录），沿用同一套行式入口。
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenDataManagement: () -> Unit = {},
    onOpenFontSize: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(),
) {
    val strings = LocalStrings.current
    val colors = LocalChatColors.current
    val isDark = LocalIsDarkTheme.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val toast = rememberDsToastState()

    var picker by remember { mutableStateOf(PickerKind.None) }
    var showKeyDialog by remember { mutableStateOf(false) }

    // 官方设置页下拉：内容整体跟手下移、松手弹簧回弹（不是 Android 默认的边缘拉伸）
    val density = LocalDensity.current
    var pullDown by remember { mutableFloatStateOf(0f) }
    val maxPullPx = with(density) { 180.dp.toPx() }
    val overscroll = remember(maxPullPx) {
        object : NestedScrollConnection {
            // 往上滚时先把下拉位移吃掉，避免「先平移再滚动」的割裂感
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && pullDown > 0f) {
                    val consumed = (-available.y).coerceAtMost(pullDown)
                    pullDown -= consumed
                    return Offset(0f, -consumed)
                }
                return Offset.Zero
            }

            // 列表已到顶仍在下拉：剩余距离按阻尼转成整体下移
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    pullDown = (pullDown + available.y * 0.35f).coerceAtMost(maxPullPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (pullDown > 0f) {
                    animate(
                        initialValue = pullDown,
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) { value, _ -> pullDown = value }
                }
                return Velocity.Zero
            }
        }
    }

    LaunchedEffect(viewModel.savedTick) {
        if (viewModel.savedTick > 0) {
            showKeyDialog = false
            toast.show(strings.apiKeySaved)
        }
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
            DsTopBar(title = strings.settings, onBack = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    // 下拉跟手位移 + 松手回弹（对齐官方设置页的下拉动画）
                    .nestedScroll(overscroll)
                    .offset { IntOffset(0, pullDown.roundToInt()) }
                    .verticalScroll(rememberScrollState()),
            ) {
                DsSettingsGroup(title = strings.settingsGroupAccount) {
                    DsSettingsRow(
                        title = "API Key",
                        icon = { KeyIcon(tint = colors.labelPrimary) },
                        value = if (settings.hasApiKey) {
                            strings.settingsValueConfigured
                        } else {
                            strings.settingsValueNotConfigured
                        },
                        onClick = { showKeyDialog = true },
                    )
                    DsSettingsRow(
                        title = strings.dataManagement,
                        icon = { PngIcon(R.drawable.ic_official_data_regular, colors.labelPrimary) },
                        onClick = onOpenDataManagement,
                    )
                }

                DsSettingsGroup(title = strings.settingsGroupApp) {
                    DsSettingsRow(
                        title = strings.settingsLocalePreference,
                        icon = {
                            PngIcon(R.drawable.ic_official_globe_language_regular, colors.labelPrimary)
                        },
                        value = if (settings.locale == AppLocale.ZH_CN) {
                            strings.settingsLocaleZhCN
                        } else {
                            strings.settingsLocaleEnUS
                        },
                        onClick = { picker = PickerKind.Locale },
                    )
                    DsSettingsRow(
                        title = strings.avatarMenuSettingsDialogThemeItemLabel,
                        // 官方外观图标深色为月亮（ic_moon_regular）、浅色为太阳
                        icon = if (isDark) {
                            {
                                DsIcon(
                                    vector = OfficialIcons.Moon,
                                    tint = colors.labelPrimary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        } else {
                            { PngIcon(R.drawable.ic_official_sun_regular, colors.labelPrimary) }
                        },
                        value = themeLabel(settings.themeMode, strings),
                        onClick = { picker = PickerKind.Theme },
                    )
                    DsSettingsRow(
                        title = strings.settingsItemFontSize,
                        icon = {
                            DsIcon(
                                vector = OfficialIcons.FontSize,
                                tint = colors.labelPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        // 官方此行不显示值
                        onClick = onOpenFontSize,
                    )
                }

                DsSettingsGroup(title = strings.settingsGroupVoice) {
                    DsSettingsRow(
                        title = strings.settingsItemVoice,
                        icon = {
                            DsIcon(
                                vector = OfficialIcons.PlayMedia,
                                tint = colors.labelPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        // 官方此行不显示值
                        onClick = { picker = PickerKind.Voice },
                    )
                }

                DsSettingsGroup(title = strings.settingsGroupAbout) {
                    DsSettingsRow(
                        title = strings.settingsItemCheckUpdate,
                        icon = { PngIcon(R.drawable.ic_official_info_outline, colors.labelPrimary) },
                        // 官方值格式为「版本名(版本号)」，如 2.10.0(301)
                        value = "${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})",
                        onClick = { toast.show(strings.upToDateToast) },
                    )
                }

                Spacer(Modifier.height(40.dp))
            }
        }

        DsToastHost(
            state = toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp),
        )
    }

    when (picker) {
        PickerKind.Voice -> DsPickerSheet(
            title = strings.settingsItemVoice,
            options = listOf(strings.voiceStellaName, strings.voiceTideName),
            selectedIndex = if (settings.voiceId == TtsApi.VOICE_TIDE) 1 else 0,
            confirmText = strings.confirm,
            onDismiss = { picker = PickerKind.None },
            onConfirm = { index ->
                viewModel.setVoiceId(
                    if (index == 1) TtsApi.VOICE_TIDE else TtsApi.VOICE_STELLA,
                )
                picker = PickerKind.None
            },
        )

        PickerKind.Locale -> DsPickerSheet(
            title = strings.settingsLocalePreference,
            options = listOf(strings.settingsLocaleZhCN, strings.settingsLocaleEnUS),
            selectedIndex = AppLocale.entries.indexOf(settings.locale),
            confirmText = strings.confirm,
            onDismiss = { picker = PickerKind.None },
            onConfirm = { index ->
                viewModel.setLocale(AppLocale.entries[index])
                picker = PickerKind.None
            },
        )

        PickerKind.Theme -> DsPickerSheet(
            title = strings.avatarMenuSettingsDialogThemeItemLabel,
            options = listOf(
                strings.avatarMenuSettingsDialogThemeSelectSystemOption,
                strings.avatarMenuSettingsDialogThemeSelectLightOption,
                strings.avatarMenuSettingsDialogThemeSelectDarkOption,
            ),
            selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
            confirmText = strings.confirm,
            onDismiss = { picker = PickerKind.None },
            onConfirm = { index ->
                viewModel.setThemeMode(ThemeMode.entries[index])
                picker = PickerKind.None
            },
        )

        PickerKind.None -> Unit
    }

    if (showKeyDialog) {
        ApiKeyDialog(
            strings = strings,
            value = viewModel.apiKeyInput,
            onValueChange = viewModel::onApiKeyChange,
            verifying = viewModel.verifying,
            failure = viewModel.failure,
            hasApiKey = settings.hasApiKey,
            onDismiss = { showKeyDialog = false },
            onSave = viewModel::saveApiKey,
        )
    }
}

/**
 * 官方 APK 提取的位图图标（drawable-xxxhdpi 里的 ic_official_*）。
 * 官方矢量表中部分图标只有位图版本，按源 alpha 蒙版上色，跟随明暗主题。
 */
@Composable
private fun PngIcon(resId: Int, tint: Color, size: Dp = 24.dp) {
    Image(
        painter = painterResource(resId),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size(size),
    )
}

/** 字体缩放档位 → 显示名 */
private fun fontScaleLabel(scale: Float): String = when {
    scale >= 1.25f -> "特大"
    scale >= 1.15f -> "超大"
    scale >= 1.075f -> "大"
    scale >= 0.975f -> "标准"
    scale >= 0.9f -> "小"
    else -> "极小"
}

/** 音色 id → 显示名 */
private fun voiceLabel(voiceId: String, strings: Strings): String =
    if (voiceId == TtsApi.VOICE_TIDE) strings.voiceTideName else strings.voiceStellaName

private fun themeLabel(mode: ThemeMode, strings: Strings): String = when (mode) {
    ThemeMode.SYSTEM -> strings.avatarMenuSettingsDialogThemeSelectSystemOption
    ThemeMode.LIGHT -> strings.avatarMenuSettingsDialogThemeSelectLightOption
    ThemeMode.DARK -> strings.avatarMenuSettingsDialogThemeSelectDarkOption
}
