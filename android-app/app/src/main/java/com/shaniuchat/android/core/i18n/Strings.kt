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
    val regenerate: String
    val back: String
    val copy: String
    val paste: String
    val sourceWebPages: String
    val sourceTitle: String
    val copied: String
    val copyFailed: String
    val unknownError: String
    val commonNetworkErrorToast: String

    // Mermaid 图表
    val mermaidSwitchPreview: String
    val mermaidSwitchCode: String
    val mermaidInlineLoading: String
    val mermaidInlineFail: String
    val mermaidInlineEmpty: String

    // 消息编辑与续写（官方 App 资源键：message_press_edit / message_press_edit_to_branch / message_continue）
    val messagePressEdit: String
    val messagePressEditToBranch: String
    val messageContinue: String
    /** 输入框上方的编辑态提示 */
    val editingHint: String
    /** 气泡点击进入的编辑态标题（官方实测「修改输入」） */
    val editInputTitle: String
    /** 操作栏「本轮用量」图标的内容描述 */
    val messageUsage: String
    /** AI 回复长按菜单 */
    val like: String
    val dislike: String
    val readAloud: String
    val share: String

    // 本轮用量面板（官方动作栏「本轮用量」图标对应的底部面板）
    val usageSheetTitle: String
    val usageSheetHint: String
    val usageInput: String
    val usageOutput: String
    val usageUnitPrice: String
    val usageTokensLabel: String
    val usageMoneyLabel: String
    val usageCacheMiss: String
    /** 带 {price} 占位，如「1 元 / 百万 tokens」 */
    val usagePricePerMillion: String
    /** 带 {percent} 占位 */
    val usageContextOccupied: String

    // 设置页
    val settingDialogAsideGeneralOptionLabel: String
    val settingDialogAsideDataOptionLabel: String
    /** 分组标题：账户 / 应用 / 关于（官方 App 的分组命名） */
    val settingsGroupAccount: String
    val settingsGroupApp: String
    val settingsGroupAbout: String
    val settingsItemVersion: String
    val settingsItemCheckUpdate: String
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

    /** 启动门槛页（等价官方登录页）的主按钮 */
    val gateStartButton: String

    /** 校验通过并已加密保存 */
    val apiKeySaved: String

    /** @param message 服务端或网络返回的错误描述 */
    fun apiKeyVerificationFailed(message: String): String

    // 会话列表
    val sessionEmptyTitle: String
    val sessionEmptyDescription: String
    val searchHint: String
    val newChat: String
    val untitledSession: String
    val renameSession: String
    val renameSessionTitle: String
    val pinSession: String
    val unpinSession: String
    val deleteSession: String
    val multiSelect: String

    /** 多选模式标题（官方 select_chat_title） */
    val selectChatsTitle: String

    /** 多选模式下已选数量（官方 session_batch_selected_count） */
    fun batchSelectedCount(count: Int): String

    /** 批量删除确认标题（官方 session_batch_delete_alert_title） */
    fun batchDeleteAlertTitle(count: Int): String

    /** 批量删除确认说明（官方 session_batch_delete_description） */
    val batchDeleteDescription: String

    /** 批量删除成功提示（官方 session_batch_delete_success_toast） */
    fun batchDeleteSuccessToast(count: Int): String

    /** 批量置顶确认（官方 session_batch_pin_alert） */
    fun batchPinAlert(count: Int): String

    /** 批量取消置顶确认（官方 session_batch_unpin_alert） */
    fun batchUnpinAlert(count: Int): String

    /** 批量置顶成功提示（官方 session_batch_pin_success_toast） */
    fun batchPinSuccessToast(count: Int): String

    /** 批量取消置顶成功提示（官方 session_batch_unpin_success_toast） */
    fun batchUnpinSuccessToast(count: Int): String
    val sessionDeleteMessage: String
    val sessionDeleteConfirm: String
    val groupToday: String
    val groupYesterday: String
    val groupLast7Days: String
    val groupLast30Days: String

    // 欢迎页
    val welcomeMessageChat250808: String
    val chatInputPlaceholder: String
    val aiDisclaimer: String
    val deepThinking: String
    val smartSearch: String
    val uploadComingSoon: String
    val autoReadAloud: String
    val thinkingNow: String
    val thinkDuration: String
    val contentCaveat: String

    // 语音输入（官方 App 资源键：voice_input_button / switch_to_voice / switch_to_text /
    // recording_label / record_swiped_up_label / record_remaining_seconds / recognizing_label）
    /** 按住说话按钮 */
    val voiceInputButton: String

    /** 切换到语音输入模式 */
    val switchToVoice: String

    /** 切换回文字输入模式 */
    val switchToText: String

    /** 录音中的默认提示 */
    val recordingLabel: String

    /** 上滑到取消区时的提示 */
    val recordSwipedUpLabel: String

    /** 识别中的提示 */
    val recognizingLabel: String

    /** 麦克风权限被拒时的提示 */
    val voicePermissionDenied: String

    /** 语音识别失败时的提示 */
    val voiceInputFailed: String

    /** 没识别到内容时的提示 */
    val voiceInputEmpty: String

    /** 语音输入被中断时的提示 */
    val voiceInputInterrupted: String

    /** 语音识别请求网络异常时的提示 */
    val voiceNetworkError: String

    /** 语音发送失败时的提示 */
    val voiceSendError: String

    /** 上传附件按钮的无障碍标签 */
    val uploadFile: String

    // 实时语音通话（官方 call_* 资源，全部取自官方文案表）
    /** 通话入口 */
    val callDeepSeek: String

    /** 通话中状态（带对方名） */
    fun callInProgress(name: String): String

    /** 接通中 */
    val callConnecting: String

    /** 正在聆听（官方 `call_listening_hint`） */
    val callListening: String

    /** 正在思考 */
    val callThinking: String

    /** 说话或轻触打断 */
    val callInterruptHint: String

    /** 通话中（通知副标题） */
    val inCall: String

    /** 结束通话 */
    val endCall: String

    /** 挂断 */
    val hangUpCall: String

    /** 重拨 */
    val redialCall: String

    /** 通话已结束 */
    val callEndedTitle: String

    /** 是否挂断当前通话？ */
    val confirmEndCall: String

    /** 显示通话字幕 */
    val showCallCaptions: String

    /** 收起通话字幕 */
    val hideCallCaptions: String

    /** 通话设置 */
    val callSettings: String

    /** 服务异常，通话中断 */
    val callServiceErrorTitle: String

    /** 服务暂时异常，本次通话已结束，请稍后重新拨打 */
    val callServiceErrorDescription: String

    /** 网络异常，请挂断后重新拨打 */
    val callNetworkErrorToast: String

    /** 通话服务异常，请稍后重试 */
    val callServiceUnavailableToast: String

    /** 正在通话中，请挂断后再操作 */
    val callAlreadyInProgressToast: String

    /** 其他设备正在通话中，请挂断后再操作 */
    val callActiveOnOtherDeviceToast: String

    /** 你已在其他设备上接通电话 */
    val callAnsweredOnAnotherDevice: String

    /** 长时间未听到声音，请重新拨打 */
    val callNoAudioTitle: String

    /** 如需继续对话，请重新拨打 */
    val callNoAudioDescription: String

    /** 通话时长已达今日上限 */
    val dailyCallLimitTitle: String

    /** 如需继续对话，请明天再拨打 */
    val dailyCallLimitDescription: String

    /** 需要麦克风权限才能通话，请在设置中开启 */
    val microphonePermissionRequiredToast: String

    /** 该账号正在通话的设备过多，请重试 */
    val tooManyActiveCallDevices: String

    /** 已被其他应用打断 */
    val callInterruptedByAnotherAppToast: String

    /** 你已静音 */
    val microphoneMutedToast: String

    /** 打开麦克风 */
    val turnOnMicrophone: String

    /** 关闭麦克风 */
    val turnOffMicrophone: String

    // 字体大小（官方 font size 页）
    val settingsItemFontSize: String
    val fontSizePreview: String
    val fontSizeHint: String
    val fontSizeFeedback: String
    val fontSizeFollowSystem: String
    val fontSizeStandard: String

    // 语音（官方 read_aloud 音色选择面板）
    val settingsGroupVoice: String
    val settingsItemVoice: String
    val voiceStellaName: String
    val voiceStellaDescription: String
    val voiceTideName: String
    val voiceTideDescription: String
    val upToDateToast: String

    // 数据管理（官方 data_controls / export_all_label / profile_delete_all_chat_button）
    val dataManagement: String
    val exportAllHistory: String
    val importHistory: String
    val deleteAllHistory: String
    val deleteAllHistoryConfirm: String
    val deleteAllHistoryDescription: String
    fun exportSucceeded(count: Int): String
    fun importSucceeded(count: Int): String
    val importFailed: String

    /** @param seconds 距离录音自动结束的剩余秒数 */
    fun recordRemainingSeconds(seconds: Int): String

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
    override val regenerate = "重新生成"
    override val back = "返回"
    override val copy = "复制"
    override val paste = "粘贴"
    override val sourceWebPages = "个网页"
    override val sourceTitle = "参考来源"
    override val copied = "已复制"
    override val copyFailed = "复制失败，请长按或选中文本后复制"
    override val unknownError = "未知错误"
    override val commonNetworkErrorToast = "网络异常，请检查你的网络状况"

    override val mermaidSwitchPreview = "图表"
    override val mermaidSwitchCode = "代码"
    override val mermaidInlineLoading = "图表生成中..."
    override val mermaidInlineFail = "渲染失败"
    override val mermaidInlineEmpty = "图表为空"

    override val messagePressEdit = "修改"
    override val messagePressEditToBranch = "修改并创建分支"
    override val messageContinue = "继续生成"
    override val editingHint = "修改"
    override val editInputTitle = "修改输入"
    override val messageUsage = "本轮用量"
    override val like = "喜欢"
    override val dislike = "不喜欢"
    override val readAloud = "朗读"
    override val share = "分享"

    override val usageSheetTitle = "本轮消耗额度"
    override val usageSheetHint = "按「空闲时段」价格估算"
    override val usageInput = "输入"
    override val usageOutput = "输出"
    override val usageUnitPrice = "单价"
    override val usageTokensLabel = "用量"
    override val usageMoneyLabel = "金额"
    override val usageCacheMiss = "缓存未命中"
    override val usagePricePerMillion = "{price} 元 / 百万 tokens"
    override val usageContextOccupied = "截止到本轮，上下文已占用 {percent}%"

    override val settingDialogAsideGeneralOptionLabel = "通用设置"
    override val settingDialogAsideDataOptionLabel = "数据管理"
    override val settingsGroupAccount = "账户"
    override val settingsGroupApp = "应用"
    override val settingsGroupAbout = "关于"
    override val settingsItemVersion = "版本"
    override val settingsItemCheckUpdate = "检查更新"
    override val settingsValueConfigured = "已配置"
    override val settingsValueNotConfigured = "未配置"
    override val settingsLocalePreference = "语言"
    override val settingsLocaleZhCN = "中文 (简体中文)"
    override val settingsLocaleEnUS = "English (United States)"
    override val avatarMenuSettingsDialogThemeItemLabel = "外观"
    override val avatarMenuSettingsDialogThemeSelectLightOption = "浅色"
    override val avatarMenuSettingsDialogThemeSelectDarkOption = "深色"
    // 官方外观值为「系统」（app_color_scheme_system），不是「跟随系统」
    override val avatarMenuSettingsDialogThemeSelectSystemOption = "系统"

    override val apiKeyStart = "输入 API Key 开始使用"
    override val apiKeyEdit = "修改 API Key"
    override val apiKeyPlaceholder = "请输入 API Key"
    override val apiKeyVerifying = "正在验证..."
    override val apiKeyInvalid = "API Key 无效，请检查后重试"
    override val apiKeySaved = "API Key 已保存"
    override val gateStartButton = "开始使用"
    override fun apiKeyVerificationFailed(message: String) = "校验失败：$message"

    override val sessionEmptyTitle = "暂无对话"
    override val sessionEmptyDescription = "你与 DeepSeek 的对话\n将展示在这里"
    override val searchHint = "搜索对话内容..."
    override val newChat = "开启新对话"
    override val untitledSession = "新对话"
    override val renameSession = "重命名"
    override val renameSessionTitle = "重命名对话"
    override val pinSession = "置顶"
    override val unpinSession = "取消置顶"
    override val deleteSession = "删除"
    override val multiSelect = "多选"
    override val selectChatsTitle = "选择对话"
    override fun batchSelectedCount(count: Int) = "已选择 $count 个对话"
    override fun batchDeleteAlertTitle(count: Int) = "删除选择的 $count 个对话?"
    override val batchDeleteDescription =
        "删除后，对话将不可恢复，由该对话生成的分享链接也将失效。"
    override fun batchDeleteSuccessToast(count: Int) = "已删除 $count 个对话"
    override fun batchPinAlert(count: Int) = "置顶选择的 $count 个对话?"
    override fun batchUnpinAlert(count: Int) = "取消置顶选择的 $count 个对话?"
    override fun batchPinSuccessToast(count: Int) = "已置顶 $count 个对话"
    override fun batchUnpinSuccessToast(count: Int) = "已取消置顶 $count 个对话"
    override val sessionDeleteMessage = "删除后，该对话将不可恢复"
    override val sessionDeleteConfirm = "删除该对话"
    override val groupToday = "今天"
    override val groupYesterday = "昨天"
    override val groupLast7Days = "7 天内"
    override val groupLast30Days = "30 天内"

    // 官方 2.10.0 实测欢迎语（arsc 基线里的 welcome_message_title_unified 已被线上文案替代）
    override val welcomeMessageChat250808 = "你好，我能帮什么忙吗？"
    override val chatInputPlaceholder = "发消息或按住说话"
    override val aiDisclaimer = "回答由 AI 生成，仅供参考"
    override val deepThinking = "深度思考"
    override val smartSearch = "智能搜索"
    override val uploadComingSoon = "文件上传将在后续版本支持"
    override val autoReadAloud = "自动朗读"
    override val thinkingNow = "正在思考…"
    override val thinkDuration = "已思考（用时 {count} 秒）"
    override val contentCaveat = "内容由 AI 生成，请仔细甄别"

    override val voiceInputButton = "按住说话"
    override val switchToVoice = "切换至语音"
    override val switchToText = "切换至文字"
    override val recordingLabel = "松手发送，上滑取消"
    override val recordSwipedUpLabel = "松手取消"
    override val recognizingLabel = "识别中"
    override val voicePermissionDenied = "请授权该权限以使用语音输入"
    override val voiceInputFailed = "语音识别失败，请重试"
    override val voiceInputEmpty = "未识别到内容"
    override val voiceInputInterrupted = "语音输入中断，请重试"
    override val voiceNetworkError = "网络异常，请稍后再试"
    override val voiceSendError = "语音发送失败"
    override val uploadFile = "上传文件"
    override val callDeepSeek = "打电话"
    override fun callInProgress(name: String) = "通话中 $name"
    override val callConnecting = "接通中"
    override val callListening = "正在聆听"
    override val callThinking = "正在思考"
    override val callInterruptHint = "说话或轻触打断"
    override val inCall = "通话中"
    override val endCall = "结束通话"
    override val hangUpCall = "挂断"
    override val redialCall = "重拨"
    override val callEndedTitle = "通话已结束"
    override val confirmEndCall = "是否挂断当前通话？"
    override val showCallCaptions = "显示通话字幕"
    override val hideCallCaptions = "收起通话字幕"
    override val callSettings = "通话设置"
    override val callServiceErrorTitle = "服务异常，通话中断"
    override val callServiceErrorDescription = "服务暂时异常，本次通话已结束，请稍后重新拨打"
    override val callNetworkErrorToast = "网络异常，请挂断后重新拨打"
    override val callServiceUnavailableToast = "通话服务异常，请稍后重试"
    override val callAlreadyInProgressToast = "正在通话中，请挂断后再操作"
    override val callActiveOnOtherDeviceToast = "其他设备正在通话中，请挂断后再操作"
    override val callAnsweredOnAnotherDevice = "你已在其他设备上接通电话"
    override val callNoAudioTitle = "长时间未听到声音，请重新拨打"
    override val callNoAudioDescription = "如需继续对话，请重新拨打"
    override val dailyCallLimitTitle = "通话时长已达今日上限"
    override val dailyCallLimitDescription = "如需继续对话，请明天再拨打"
    override val microphonePermissionRequiredToast = "需要麦克风权限才能通话，请在设置中开启"
    override val tooManyActiveCallDevices = "该账号正在通话的设备过多，请重试"
    override val callInterruptedByAnotherAppToast = "已被其他应用打断"
    override val microphoneMutedToast = "你已静音"
    override val turnOnMicrophone = "打开麦克风"
    override val turnOffMicrophone = "关闭麦克风"
    override val settingsItemFontSize = "字体大小"
    override val fontSizePreview = "预览文字大小"
    override val fontSizeHint = "你可以拖动滑块来调整字体大小。"
    override val fontSizeFeedback = "如果在使用过程中存在问题或建议，可反馈给 DeepSeek 团队。"
    override val fontSizeFollowSystem = "跟随系统"
    override val fontSizeStandard = "标准"
    override val settingsGroupVoice = "语音"
    override val settingsItemVoice = "朗读音色"
    override val voiceStellaName = "星海"
    override val voiceStellaDescription = "温柔清晰"
    override val voiceTideName = "潮汐"
    override val voiceTideDescription = "明快活泼"
    override val upToDateToast = "当前已是最新版本"
    override val dataManagement = "数据管理"
    override val exportAllHistory = "导出所有历史对话"
    override val importHistory = "导入历史对话"
    override val deleteAllHistory = "删除所有历史对话"
    override val deleteAllHistoryConfirm = "删除所有历史对话"
    override val deleteAllHistoryDescription =
        "删除后，所有对话将被清除且无法恢复，由这些对话生成的分享链接也将失效。"
    override fun exportSucceeded(count: Int) = "已导出 $count 个对话"
    override fun importSucceeded(count: Int) = "已导入 $count 个对话"
    override val importFailed = "导入失败，请检查文件格式"
    override fun recordRemainingSeconds(seconds: Int) = "录音将在 $seconds 秒后结束"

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
    override val regenerate = "Regenerate"
    override val back = "Back"
    override val copy = "Copy"
    override val paste = "Paste"
    override val sourceWebPages = "web pages"
    override val sourceTitle = "Sources"
    override val copied = "Copied"
    override val copyFailed = "Copy failed. Long-press or select the text to copy it."
    override val unknownError = "Unknown error"
    override val commonNetworkErrorToast = "Network error. Please check your connection."

    override val mermaidSwitchPreview = "Diagram"
    override val mermaidSwitchCode = "Code"
    override val mermaidInlineLoading = "Rendering diagram..."
    override val mermaidInlineFail = "Rendering failed."
    override val mermaidInlineEmpty = "This diagram is empty."

    override val messagePressEdit = "Edit"
    override val messagePressEditToBranch = "Edit to branch"
    override val messageContinue = "Continue"
    override val editingHint = "Edit"
    override val editInputTitle = "Edit input"
    override val messageUsage = "Usage"
    override val like = "Like"
    override val dislike = "Dislike"
    override val readAloud = "Read aloud"
    override val share = "Share"

    override val usageSheetTitle = "Usage this round"
    override val usageSheetHint = "Estimated at off-peak pricing"
    override val usageInput = "Input"
    override val usageOutput = "Output"
    override val usageUnitPrice = "Unit price"
    override val usageTokensLabel = "Tokens"
    override val usageMoneyLabel = "Cost"
    override val usageCacheMiss = "Cache miss"
    override val usagePricePerMillion = "¥{price} / 1M tokens"
    override val usageContextOccupied = "Up to this round, {percent}% of context used"

    override val settingDialogAsideGeneralOptionLabel = "General"
    override val settingDialogAsideDataOptionLabel = "Data"
    override val settingsGroupAccount = "Account"
    override val settingsGroupApp = "App"
    override val settingsGroupAbout = "About"
    override val settingsItemVersion = "Version"
    override val settingsItemCheckUpdate = "Check for updates"
    override val settingsValueConfigured = "Configured"
    override val settingsValueNotConfigured = "Not set"
    override val settingsLocalePreference = "Language"
    override val settingsLocaleZhCN = "中文 (简体中文)"
    override val settingsLocaleEnUS = "English (United States)"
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
    override val gateStartButton = "Get started"
    override fun apiKeyVerificationFailed(message: String) = "Verification failed: $message"

    override val sessionEmptyTitle = "No conversations yet"
    override val sessionEmptyDescription = "Your chats with DeepSeek\nwill appear here"
    override val searchHint = "Search chats..."
    override val newChat = "New chat"
    override val untitledSession = "New chat"
    override val renameSession = "Rename"
    override val renameSessionTitle = "Rename chat"
    override val pinSession = "Pin"
    override val unpinSession = "Unpin"
    override val deleteSession = "Delete"
    override val multiSelect = "Select"
    override val selectChatsTitle = "Select Chats"
    override fun batchSelectedCount(count: Int) =
        if (count == 1) "$count chat selected" else "$count chats selected"
    override fun batchDeleteAlertTitle(count: Int) =
        if (count == 1) "Delete the selected $count chat?" else "Delete the selected $count chats?"
    override val batchDeleteDescription =
        "Deleted chats can't be recovered. Share links from them will be disabled."
    override fun batchDeleteSuccessToast(count: Int) =
        if (count == 1) "Deleted $count chat" else "Deleted $count chats"
    override fun batchPinAlert(count: Int) =
        if (count == 1) "Pin the selected $count chat?" else "Pin the selected $count chats?"
    override fun batchUnpinAlert(count: Int) =
        if (count == 1) "Unpin the selected $count chat?" else "Unpin the selected $count chats?"
    override fun batchPinSuccessToast(count: Int) =
        if (count == 1) "Pinned $count chat" else "Pinned $count chats"
    override fun batchUnpinSuccessToast(count: Int) =
        if (count == 1) "Unpinned $count chat" else "Unpinned $count chats"
    override val sessionDeleteMessage = "This chat cannot be restored after deletion."
    override val sessionDeleteConfirm = "Delete chat"
    override val groupToday = "Today"
    override val groupYesterday = "Yesterday"
    override val groupLast7Days = "Previous 7 days"
    override val groupLast30Days = "Previous 30 days"

    override val welcomeMessageChat250808 = "Hello, how can I help you?"
    override val chatInputPlaceholder = "Type a message or hold to speak"
    override val aiDisclaimer = "Answers are generated by AI and for reference only"
    override val deepThinking = "Deep thinking"
    override val smartSearch = "Smart search"
    override val uploadComingSoon = "File upload is coming soon"
    override val autoReadAloud = "Auto read aloud"
    override val thinkingNow = "Thinking…"
    override val thinkDuration = "Thought for {count}s"
    override val contentCaveat = "Content is AI-generated. Please verify important information."

    override val voiceInputButton = "Hold to speak"
    override val switchToVoice = "Switch to voice"
    override val switchToText = "Switch to text"
    override val recordingLabel = "Release to send, slide up to cancel"
    override val recordSwipedUpLabel = "Release to cancel"
    override val recognizingLabel = "Recognizing…"
    override val voicePermissionDenied = "Please allow microphone access for voice input"
    override val voiceInputFailed = "Voice recognition failed. Please try again."
    override val voiceInputEmpty = "No content recognized"
    override val voiceInputInterrupted = "Voice input was interrupted. Please try again."
    override val voiceNetworkError = "Network error. Please try again later."
    override val voiceSendError = "Failed to send voice message"
    override val uploadFile = "Upload file"
    override val callDeepSeek = "Call DeepSeek"
    override fun callInProgress(name: String) = "In call $name"
    override val callConnecting = "Connecting"
    override val callListening = "Listening"
    override val callThinking = "Thinking"
    override val callInterruptHint = "Speak or tap to interrupt"
    override val inCall = "In call"
    override val endCall = "End call"
    override val hangUpCall = "Hang up"
    override val redialCall = "Redial"
    override val callEndedTitle = "Call ended"
    override val confirmEndCall = "End the current call?"
    override val showCallCaptions = "Show captions"
    override val hideCallCaptions = "Hide captions"
    override val callSettings = "Call settings"
    override val callServiceErrorTitle = "Call ended due to a service error"
    override val callServiceErrorDescription =
        "The service is temporarily unavailable. Please try calling again later."
    override val callNetworkErrorToast = "Network error. End the call and try again."
    override val callServiceUnavailableToast = "Call service unavailable. Please try again later."
    override val callAlreadyInProgressToast =
        "You're currently on a call. End it before continuing."
    override val callActiveOnOtherDeviceToast =
        "A call is active on another device. End it before continuing."
    override val callAnsweredOnAnotherDevice = "You've answered the call on another device."
    override val callNoAudioTitle = "No audio detected for a while. Please call again."
    override val callNoAudioDescription = "Please call again to continue."
    override val dailyCallLimitTitle = "Today's call limit reached"
    override val dailyCallLimitDescription = "Please call again tomorrow to continue."
    override val microphonePermissionRequiredToast =
        "Microphone access is required for calls. Enable it in Settings."
    override val tooManyActiveCallDevices =
        "Too many devices are currently on a call with this account. Please try again."
    override val callInterruptedByAnotherAppToast = "Interrupted by another app"
    override val microphoneMutedToast = "You're muted."
    override val turnOnMicrophone = "Turn on microphone"
    override val turnOffMicrophone = "Turn off microphone"
    override val settingsItemFontSize = "Font size"
    override val fontSizePreview = "Preview text size"
    override val fontSizeHint = "Drag the slider to adjust the text size."
    override val fontSizeFeedback = "If you have any issues or suggestions, please share them with the DeepSeek team."
    override val fontSizeFollowSystem = "Follow system"
    override val fontSizeStandard = "Standard"
    override val settingsGroupVoice = "Voice"
    override val settingsItemVoice = "Read-aloud voice"
    override val voiceStellaName = "Stella"
    override val voiceStellaDescription = "Soft and clear"
    override val voiceTideName = "Tide"
    override val voiceTideDescription = "Bright and lively"
    override val upToDateToast = "You're up to date"
    override val dataManagement = "Data management"
    override val exportAllHistory = "Export data"
    override val importHistory = "Import chat history"
    override val deleteAllHistory = "Delete all chats"
    override val deleteAllHistoryConfirm = "Delete all chats"
    override val deleteAllHistoryDescription =
        "Once deleted, all chats will be cleared and cannot be recovered. " +
            "Shared links from these chats will also be invalid."
    override fun exportSucceeded(count: Int) = "Exported $count chats"
    override fun importSucceeded(count: Int) = "Imported $count chats"
    override val importFailed = "Import failed. Please check the file format."
    override fun recordRemainingSeconds(seconds: Int) = "Recording will end in $seconds seconds"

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
