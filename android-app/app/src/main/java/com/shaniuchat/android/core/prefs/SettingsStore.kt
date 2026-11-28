package com.shaniuchat.android.core.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shaniuchat.android.data.remote.TtsApi
import com.shaniuchat.android.core.crypto.SecretStore
import com.shaniuchat.android.core.i18n.AppLocale
import com.shaniuchat.android.design.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 非敏感设置，供 UI 直接订阅 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val locale: AppLocale = AppLocale.ZH_CN,
    /** 朗读音色（TTS voice_id） */
    val voiceId: String = TtsApi.VOICE_STELLA,
    /** 字体缩放档位（1.0 为标准） */
    val fontScale: Float = 1f,
    /** 字体大小是否跟随系统 */
    val fontFollowSystem: Boolean = true,
    /** 仅表示「是否已保存 Key」，明文/密文都不进入该对象 */
    val hasApiKey: Boolean = false,
)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * 设置持久化。
 *
 * API Key 经 [SecretStore] 加密后以密文形式存在同一个 DataStore 中，
 * 但 [AppSettings] 只暴露 `hasApiKey` 布尔值，避免明文在 UI 层流动。
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val voiceId = stringPreferencesKey("voice_id")
        val fontScale = floatPreferencesKey("font_scale")
        val fontFollowSystem = booleanPreferencesKey("font_follow_system")
        val locale = stringPreferencesKey("locale")
        val apiKeyCipher = stringPreferencesKey("api_key_cipher")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.themeMode]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            locale = AppLocale.fromTag(prefs[Keys.locale]),
            voiceId = prefs[Keys.voiceId] ?: TtsApi.VOICE_STELLA,
            fontScale = prefs[Keys.fontScale] ?: 1f,
            fontFollowSystem = prefs[Keys.fontFollowSystem] ?: true,
            hasApiKey = !prefs[Keys.apiKeyCipher].isNullOrBlank(),
        )
    }

    /** 读取朗读音色（TTS voice_id） */
    suspend fun readVoiceId(): String =
        context.settingsDataStore.data.first()[Keys.voiceId] ?: TtsApi.VOICE_STELLA

    /** 设置字体缩放档位 */
    suspend fun setFontScale(scale: Float) {
        context.settingsDataStore.edit { it[Keys.fontScale] = scale }
    }

    /** 设置是否跟随系统字体大小 */
    suspend fun setFontFollowSystem(follow: Boolean) {
        context.settingsDataStore.edit { it[Keys.fontFollowSystem] = follow }
    }

    /** 设置朗读音色（TTS voice_id） */
    suspend fun setVoiceId(voiceId: String) {
        context.settingsDataStore.edit { it[Keys.voiceId] = voiceId }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.themeMode] = mode.name }
    }

    suspend fun setLocale(locale: AppLocale) {
        context.settingsDataStore.edit { it[Keys.locale] = locale.tag }
    }

    /** 传 null 表示清除 */
    suspend fun setApiKey(plain: String?) {
        if (plain.isNullOrBlank()) {
            context.settingsDataStore.edit { it.remove(Keys.apiKeyCipher) }
            return
        }
        val cipher = SecretStore.encrypt(plain)
            ?: throw IllegalStateException("API key encryption failed")
        context.settingsDataStore.edit { it[Keys.apiKeyCipher] = cipher }
    }

    /**
     * 读取明文 Key。
     * @return null 表示未设置，或密文已无法解密（Keystore 失效），此时应提示重新输入
     */
    suspend fun readApiKey(): String? {
        val cipher = context.settingsDataStore.data.first()[Keys.apiKeyCipher] ?: return null
        return SecretStore.decrypt(cipher)
    }

    suspend fun clearApiKey() {
        context.settingsDataStore.edit { it.remove(Keys.apiKeyCipher) }
    }
}
