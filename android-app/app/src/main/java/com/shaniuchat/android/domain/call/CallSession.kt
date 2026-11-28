package com.shaniuchat.android.domain.call

/**
 * 实时语音通话的状态机。
 *
 * 官方 DeepSeek App 的通话是「打字机」式：模型说话时是 [LISTENING]，
 * 思考时切到 [THINKING]，用户一开口就打断模型。
 *
 * 状态流转：
 * ```
 * IDLE → CONNECTING → LISTENING ⇄ THINKING → ENDED
 *                     ↓
 *                   ERROR
 * ```
 */
enum class CallStatus {
    /** 未发起通话 */
    IDLE,

    /** 正在接通 */
    CONNECTING,

    /** 模型正在说话 */
    LISTENING,

    /** 模型正在思考 */
    THINKING,

    /** 通话已结束（待评价） */
    ENDED,

    /** 异常中断 */
    ERROR,
}

/**
 * 通话异常分类，对应官方的错误文案。
 */
enum class CallError {
    /** 网络异常 */
    NETWORK,

    /** 服务异常 */
    SERVICE,

    /** 长时间未听到声音 */
    NO_AUDIO,

    /** 达到今日通话时长上限 */
    DAILY_LIMIT,

    /** 对话超出长度限制 */
    LENGTH_LIMIT,

    /** 麦克风权限缺失 */
    PERMISSION_DENIED,
}

/**
 * 通话过程中的一条字幕。
 *
 * 官方通话界面有「显示/收起通话字幕」开关，字幕即模型的实时转写。
 */
data class CallCaption(
    val text: String,
    /** 是否为模型的思考内容（思考不参与字幕朗读） */
    val thinking: Boolean = false,
)

/**
 * 通话会话。
 */
data class CallSession(
    val status: CallStatus = CallStatus.IDLE,
    /** 已进行的秒数 */
    val elapsedSeconds: Int = 0,
    /** 实时字幕 */
    val captions: List<CallCaption> = emptyList(),
    /** 麦克风是否静音 */
    val muted: Boolean = false,
    /** 异常信息 */
    val error: CallError? = null,
) {
    val isActive: Boolean
        get() = status == CallStatus.CONNECTING ||
            status == CallStatus.LISTENING ||
            status == CallStatus.THINKING
}
