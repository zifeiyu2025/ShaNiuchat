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
import androidx.compose.runtime.collectAsState
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.core.i18n.stringsFor
import com.shaniuchat.android.design.theme.ChatTheme
import com.shaniuchat.android.design.theme.ThemeMode
import com.shaniuchat.android.feature.settings.SettingsScreen
import com.shaniuchat.android.feature.welcome.WelcomeScreen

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

            ChatTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalStrings provides strings) {
                    AppRoot(hasApiKey = settings?.hasApiKey == true)
                }
            }
        }
    }
}

private object Route {
    const val WELCOME = "welcome"
    const val SETTINGS = "settings"
}

/**
 * 极简路由。
 *
 * P1 只有两个页面，用状态切换即可；P2 引入会话列表与聊天页时再换成 navigation-compose。
 */
@androidx.compose.runtime.Composable
private fun AppRoot(hasApiKey: Boolean) {
    var route by rememberSaveable { mutableStateOf(Route.WELCOME) }

    BackHandler(enabled = route != Route.WELCOME) {
        route = Route.WELCOME
    }

    when (route) {
        Route.SETTINGS -> SettingsScreen(onBack = { route = Route.WELCOME })
        else -> WelcomeScreen(
            hasApiKey = hasApiKey,
            onOpenSettings = { route = Route.SETTINGS },
        )
    }
}
