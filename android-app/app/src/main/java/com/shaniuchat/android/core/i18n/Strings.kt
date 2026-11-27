package com.shaniuchat.android.core.i18n

import androidx.compose.runtime.staticCompositionLocalOf

/** 语言，对应设置项的「简体中文 / English」 */
enum class AppLocale(val tag: String) {
    ZH_CN("zh-CN"),
    EN_US("en-US"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLocale = entries.firstOrNull { it.tag == tag } ?: ZH_CN
    }
}

/**
 * 界面文案。
 *
 * 键名沿用 chat-demo 的 i18n 文案文件（zh.ts / en.ts），便于后续逐条比对补齐；
 * P1 只声明本阶段用到的条目，后续阶段按需扩展，不做无用占位。
 */
interface Strings {
    val appName: String

    // 通用
    val settings: String
    val cancel: String
    val confirm: String
    val delete: String
    val close: String
    val save: String
    val retry: String
    val back: String
    val copy: String
    val copied: String
    val copyFailed: String
    val unknownError: String
    val commonNetworkErrorToast: String

    // 设置页
    val settingDialogAsideGeneralOptionLabel: String
    val settingDialogAsideDataOptionLabel: String
    /** 分组标题：账户 / 应用 / 关于（官方 App 的分组命名） */
    val settingsGroupAccount: String
    val settingsGroupApp: String
    val settingsGroupAbout: String
    val settingsItemVersion: String
    val settingsValueConfigured: String
    val settingsValueNotConfigured: String
    val settingsLocalePreference: String
    val settingsLocaleZhCN: String
    val settingsLocaleEnUS: String
    val avatarMenuSettingsDialogThemeItemLabel: String
    val avatarMenuSettingsDialogThemeSelectLightOption: String
    val avatarMenuSettingsDialogThemeSelectDarkOption: String
    val avatarMenuSettingsDialogThemeSelectSystemOption: String

    // API Key
    val apiKeyStart: String
    val apiKeyEdit: String
    val apiKeyPlaceholder: String
    val apiKeyVerifying: String
    val apiKeyInvalid: String

    /** 校验通过并已加密保存 */
    val apiKeySaved: String

    /** @param message 服务端或网络返回的错误描述 */
    fun apiKeyVerificationFailed(message: String): String

    // 欢迎页
    val welcomeMessageChat250808: String
    val contentCaveat: String

    // 提示
    val apiKeyInvalidRetry: String
    val insufficientBalance: String
    val rateLimited: String
    val completionServerBusyToast: String
}

object ZhStrings : Strings {
    override val appName = "ShaNiuchat"

    override val settings = "设置"
    override val cancel = "取消"
    override val confirm = "确定"
    override val delete = "删除"
    override val close = "关闭"
    override val save = "保存"
    override val retry = "重试"
    override val back = "返回"
    override val copy = "复制"
    override val copied = "已复制"
    override val copyFailed = "复制失败，请长按或选中文本后复制"
    override val unknownError = "未知错误"
    override val commonNetworkErrorToast = "网络异常，请检查你的网络状况"

    override val settingDialogAsideGeneralOptionLabel = "通用设置"
    override val settingDialogAsideDataOptionLabel = "数据管理"
    override val settingsGroupAccount = "账户"
    override val settingsGroupApp = "应用"
    override val settingsGroupAbout = "关于"
    override val settingsItemVersion = "版本"
    override val settingsValueConfigured = "已配置"
    override val settingsValueNotConfigured = "未配置"
    override val settingsLocalePreference = "语言"
    override val settingsLocaleZhCN = "简体中文"
    override val settingsLocaleEnUS = "English"
    override val avatarMenuSettingsDialogThemeItemLabel = "外观"
    override val avatarMenuSettingsDialogThemeSelectLightOption = "浅色"
    override val avatarMenuSettingsDialogThemeSelectDarkOption = "深色"
    override val avatarMenuSettingsDialogThemeSelectSystemOption = "跟随系统"

    override val apiKeyStart = "输入 API Key 开始使用"
    override val apiKeyEdit = "修改 API Key"
    override val apiKeyPlaceholder = "请输入 API Key"
    override val apiKeyVerifying = "正在验证..."
    override val apiKeyInvalid = "API Key 无效，请检查后重试"
    override val apiKeySaved = "API Key 已保存"
    override fun apiKeyVerificationFailed(message: String) = "校验失败：$message"

    override val welcomeMessageChat250808 = "嗨！今天想聊些什么？"
    override val contentCaveat = "内容由 AI 生成，请仔细甄别"

    override val apiKeyInvalidRetry = "API Key 无效，请更换后重试"
    override val insufficientBalance = "账户余额不足"
    override val rateLimited = "操作过于频繁，请稍后再试"
    override val completionServerBusyToast = "服务器繁忙，请稍后再试"
}

object EnStrings : Strings {
    override val appName = "ShaNiuchat"

    override val settings = "Settings"
    override val cancel = "Cancel"
    override val confirm = "OK"
    override val delete = "Delete"
    override val close = "Close"
    override val save = "Save"
    override val retry = "Retry"
    override val back = "Back"
    override val copy = "Copy"
    override val copied = "Copied"
    override val copyFailed = "Copy failed. Long-press or select the text to copy it."
    override val unknownError = "Unknown error"
    override val commonNetworkErrorToast = "Network error. Please check your connection."

    override val settingDialogAsideGeneralOptionLabel = "General"
    override val settingDialogAsideDataOptionLabel = "Data"
    override val settingsGroupAccount = "Account"
    override val settingsGroupApp = "App"
    override val settingsGroupAbout = "About"
    override val settingsItemVersion = "Version"
    override val settingsValueConfigured = "Configured"
    override val settingsValueNotConfigured = "Not set"
    override val settingsLocalePreference = "Language"
    override val settingsLocaleZhCN = "简体中文"
    override val settingsLocaleEnUS = "English"
    override val avatarMenuSettingsDialogThemeItemLabel = "Appearance"
    override val avatarMenuSettingsDialogThemeSelectLightOption = "Light"
    override val avatarMenuSettingsDialogThemeSelectDarkOption = "Dark"
    override val avatarMenuSettingsDialogThemeSelectSystemOption = "System"

    override val apiKeyStart = "Enter your API key to get started"
    override val apiKeyEdit = "Change API key"
    override val apiKeyPlaceholder = "Enter API key"
    override val apiKeyVerifying = "Verifying…"
    override val apiKeyInvalid = "Invalid API key. Please check and try again."
    override val apiKeySaved = "API key saved"
    override fun apiKeyVerificationFailed(message: String) = "Verification failed: $message"

    override val welcomeMessageChat250808 = "Hi! What would you like to chat about?"
    override val contentCaveat = "Content is AI-generated. Please verify important information."

    override val apiKeyInvalidRetry = "Invalid API key. Please change it and try again."
    override val insufficientBalance = "Insufficient balance"
    override val rateLimited = "Too many requests. Please try again later."
    override val completionServerBusyToast = "Server is busy. Please try again later."
}

fun stringsFor(locale: AppLocale): Strings = when (locale) {
    AppLocale.ZH_CN -> ZhStrings
    AppLocale.EN_US -> EnStrings
}

val LocalStrings = staticCompositionLocalOf<Strings> { ZhStrings }
