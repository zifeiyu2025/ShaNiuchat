package com.shaniuchat.android.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.core.i18n.AppLocale
import com.shaniuchat.android.core.prefs.AppSettings
import com.shaniuchat.android.data.remote.ApiFailure
import com.shaniuchat.android.design.theme.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel : ViewModel() {

    private val store = AppGraph.settingsStore
    private val modelsApi = AppGraph.modelsApi

    val settings: StateFlow<AppSettings> = store.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings(),
    )

    var apiKeyInput by mutableStateOf("")
        private set

    var verifying by mutableStateOf(false)
        private set

    /** 上次校验失败的原因；为 null 表示无错误 */
    var failure by mutableStateOf<ApiFailure?>(null)
        private set

    /** 每次保存成功自增，供 UI 触发一次提示 */
    var savedTick by mutableIntStateOf(0)
        private set

    fun onApiKeyChange(value: String) {
        apiKeyInput = value
        if (failure != null) failure = null
    }

    /**
     * 校验并保存。
     * 先请求 `GET /models` 确认 Key 可用，通过后才写入 Keystore 加密存储——
     * 避免把一个无效 Key 存进去，让用户下次启动又面对一次失败。
     */
    fun saveApiKey() {
        val key = apiKeyInput.trim()
        if (key.isEmpty() || verifying) return

        viewModelScope.launch {
            verifying = true
            failure = null
            val result = modelsApi.verifyKey(key)
            verifying = false

            result.fold(
                onSuccess = {
                    val saved = runCatching { store.setApiKey(key) }.isSuccess
                    if (saved) {
                        apiKeyInput = ""
                        savedTick++
                    } else {
                        failure = ApiFailure.Protocol(0, "keystore unavailable")
                    }
                },
                onFailure = { error ->
                    failure = error as? ApiFailure ?: ApiFailure.Network(error)
                },
            )
        }
    }

    fun clearApiKey() {
        viewModelScope.launch { store.clearApiKey() }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { store.setThemeMode(mode) }
    }

    fun setLocale(locale: AppLocale) {
        viewModelScope.launch { store.setLocale(locale) }
    }

    /** 设置字体缩放档位 */
    fun setFontScale(scale: Float) {
        viewModelScope.launch { store.setFontScale(scale) }
    }

    /** 设置是否跟随系统字体大小 */
    fun setFontFollowSystem(follow: Boolean) {
        viewModelScope.launch { store.setFontFollowSystem(follow) }
    }

    /** 切换朗读音色 */
    fun setVoiceId(voiceId: String) {
        viewModelScope.launch { store.setVoiceId(voiceId) }
    }
}
