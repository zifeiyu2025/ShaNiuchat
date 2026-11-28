package com.shaniuchat.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.stringsFor
import com.shaniuchat.android.design.theme.ChatTheme
import com.shaniuchat.android.design.theme.ThemeMode
import com.shaniuchat.android.feature.chat.HomeScreen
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
                        AppRoot(hasApiKey = settings?.hasApiKey == true)
                    }
                }
            }
        }
    }
}

private object Route {
    const val WELCOME = "welcome"
    const val SETTINGS = "settings"
    const val DATA_MANAGEMENT = "data_management"
    const val FONT_SIZE = "font_size"
}

/**
 * 极简路由。
 *
 * P1 只有两个页面，用状态切换即可；P2 引入会话列表与聊天页时再换成 navigation-compose。
 */
@androidx.compose.runtime.Composable
private fun AppRoot(hasApiKey: Boolean) {
    var route by rememberSaveable { mutableStateOf(Route.WELCOME) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    BackHandler(enabled = route != Route.WELCOME) {
        // 子页面逐级返回，不要直接跳回首页
        route = when (route) {
            Route.DATA_MANAGEMENT -> Route.SETTINGS
            Route.FONT_SIZE -> Route.SETTINGS
            else -> Route.WELCOME
        }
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

        Route.DATA_MANAGEMENT -> DataManagementScreen(
            onBack = { route = Route.SETTINGS },
            onDeleteAll = {
                scope.launch { AppGraph.chatRepository.deleteAll() }
                route = Route.SETTINGS
            },
        )
        else -> HomeScreen(
            hasApiKey = hasApiKey,
            onOpenSettings = { route = Route.SETTINGS },
        )
    }
}
