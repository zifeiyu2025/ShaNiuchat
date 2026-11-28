package com.shaniuchat.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.stringsFor
import com.shaniuchat.android.design.theme.ChatTheme
import com.shaniuchat.android.design.theme.LocalChatColors
import com.shaniuchat.android.design.theme.ThemeMode
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shaniuchat.android.feature.call.CallViewModel
import com.shaniuchat.android.feature.call.DemoCallService
import com.shaniuchat.android.feature.call.LocalCallService
import com.shaniuchat.android.feature.call.CallScreen
import com.shaniuchat.android.feature.chat.HomeScreen
import com.shaniuchat.android.feature.settings.ApiKeyGateScreen
import com.shaniuchat.android.feature.settings.DataManagementScreen
import com.shaniuchat.android.feature.settings.FontSizeScreen
import com.shaniuchat.android.feature.settings.SettingsScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val settings by AppGraph.settingsStore.settings.collectAsState(initial = null)
            val systemDark = isSystemInDarkTheme()

            val themeMode = settings?.themeMode ?: ThemeMode.SYSTEM
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val strings = stringsFor(settings?.locale ?: com.shaniuchat.android.core.i18n.AppLocale.ZH_CN)

            // 字体大小：覆盖 LocalDensity 的 fontScale，
            // 所有 sp 单位会自动跟着缩放，无需改动各处字号
            val base = LocalDensity.current
            val followSystem = settings?.fontFollowSystem ?: true
            val scale = when {
                followSystem -> base.fontScale
                else -> base.fontScale * (settings?.fontScale ?: 1f)
            }

            ChatTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalStrings provides strings) {
                    CompositionLocalProvider(
                        LocalDensity provides Density(base.density, scale),
                    ) {
                        AppRoot(
                            ready = settings != null,
                            hasApiKey = settings?.hasApiKey == true,
                        )
                    }
                }
            }
        }
    }
}

private object Route {
    const val GATE = "gate"
    const val WELCOME = "welcome"
    const val SETTINGS = "settings"
    const val DATA_MANAGEMENT = "data_management"
    const val FONT_SIZE = "font_size"
    const val CALL = "call"
}

/**
 * 极简路由。
 *
 * P1 只有两个页面，用状态切换即可；P2 引入会话列表与聊天页时再换成 navigation-compose。
 *
 * 启动门槛（对位官方登录页）：未配置 API Key 时只能停在门槛页，验证通过才进主界面。
 */
@androidx.compose.runtime.Composable
private fun AppRoot(ready: Boolean, hasApiKey: Boolean) {
    var route by rememberSaveable { mutableStateOf(Route.WELCOME) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    // 通话服务：复用现有的 ASR / 对话 API / TTS 链路。
    // API Key 与音色是 suspend 读取，所以服务延迟创建。
    val callVm: CallViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                CallViewModel(
                    serviceProvider = {
                        val apiKey = AppGraph.settingsStore.readApiKey().orEmpty()
                        if (apiKey.isBlank()) {
                            // 没有 Key 就跑本地演示，把 UI 与状态机走通
                            DemoCallService()
                        } else {
                            LocalCallService(
                                apiKey = apiKey,
                                voiceId = AppGraph.settingsStore.readVoiceId(),
                            )
                        }
                    },
                )
            }
        },
    )

    // 麦克风权限：通话必需
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            route = Route.CALL
            callVm.startCall(hasPermission = true)
        }
    }

    BackHandler(enabled = route != Route.WELCOME && route != Route.GATE) {
        // 子页面逐级返回，不要直接跳回首页
        route = when (route) {
            Route.DATA_MANAGEMENT -> Route.SETTINGS
            Route.FONT_SIZE -> Route.SETTINGS
            Route.CALL -> Route.WELCOME
            else -> Route.WELCOME
        }
    }

    // 设置尚未从 DataStore 读出前不渲染任何页面，避免门槛页闪现
    if (!ready) {
        Box(Modifier.fillMaxSize().background(LocalChatColors.current.chatFill))
        return
    }

    // 门槛优先：无 Key 时无论之前停在哪个页面，一律回到门槛页（等价官方未登录态）
    if (!hasApiKey) {
        ApiKeyGateScreen(onDone = { route = Route.WELCOME })
        return
    }

    when (route) {
        Route.SETTINGS -> SettingsScreen(
            onBack = { route = Route.WELCOME },
            onOpenDataManagement = { route = Route.DATA_MANAGEMENT },
            onOpenFontSize = { route = Route.FONT_SIZE },
        )

        Route.FONT_SIZE -> {
            val settings by AppGraph.settingsStore.settings.collectAsState(initial = null)
            FontSizeScreen(
                fontScale = settings?.fontScale ?: 1f,
                followSystem = settings?.fontFollowSystem ?: true,
                onScaleChange = { scale ->
                    scope.launch { AppGraph.settingsStore.setFontScale(scale) }
                },
                onFollowSystemChange = { follow ->
                    scope.launch { AppGraph.settingsStore.setFontFollowSystem(follow) }
                },
                onBack = { route = Route.SETTINGS },
            )
        }

        Route.CALL -> {
            val callSession by callVm.session.collectAsState()

            CallScreen(
                session = callSession,
                onHangUp = { callVm.hangUp() },
                onToggleMute = { callVm.toggleMute() },
                onRedial = { callVm.redial(hasPermission = true) },
                onExit = { route = Route.WELCOME },
            )
        }

        Route.DATA_MANAGEMENT -> DataManagementScreen(
            onBack = { route = Route.SETTINGS },
            onDeleteAll = {
                scope.launch { AppGraph.chatRepository.deleteAll() }
                route = Route.SETTINGS
            },
        )
        else -> HomeScreen(
            onOpenSettings = { route = Route.SETTINGS },
            onStartCall = {
                // 需要麦克风权限才能通话
                if (ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    route = Route.CALL
                    callVm.startCall(hasPermission = true)
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        )
    }
}
