package com.shaniuchat.android.domain.call

/**
 * 实时语音通话的服务接口。
 *
 * 官方 DeepSeek App 的通话架构（APK 逆向得到）：
 * - 信令走自有网关：`POST /api/v0/call/start`（请求体 `TrtcCallStartRequest`，
 *   字段 `chatSessionId`）、`POST /api/v0/call/stop`（`CallStopRequest(sessionId)`）
 * - 音频走**腾讯云 TRTC**（`com.tencent.liteav.trtc`），房间信息为 `CallRoom(roomId=…)`
 * - 通话是**绑定在某个会话上的**：通话与聊天历史共享 `chatSessionId`
 *
 * 这些接口都需要官方账号态才能拿到凭证，本应用没有服务端账号体系，因此：
 *
 * - **接口先定好**，UI 与状态机可以完整跑通；
 * - 具体的信令与 TRTC 通道由后续接入时填充实现。
 *
 * 实现方需要保证：
 * 1. [connect] 建立通话，成功后进入 [CallStatus.CONNECTING] → [CallStatus.LISTENING]；
 * 2. 模型说话时推 [CallEvent.Caption]，用户打断时切 [CallStatus.THINKING]；
 * 3. [hangUp] 结束通话并给出 [CallEvent.Ended]。
 */
interface CallService {

    /** 当前是否有正在进行的通话 */
    val isInCall: Boolean

    /**
     * 发起通话。
     *
     * @param chatSessionId 关联的会话 id —— 官方通话与聊天历史共享同一个会话
     * @param onEvent 事件回调，由调用方转发给状态机
     */
    suspend fun connect(chatSessionId: String, onEvent: (CallEvent) -> Unit)

    /** 挂断通话 */
    suspend fun hangUp()

    /** 静音 / 取消静音 */
    suspend fun setMuted(muted: Boolean)
}

/**
 * 通话过程中的事件。
 */
sealed interface CallEvent {

    /** 通话已接通，进入聆听态 */
    data object Connected : CallEvent

    /** 状态变化 */
    data class StatusChanged(val status: CallStatus) : CallEvent

    /** 一条字幕（模型转写或思考） */
    data class Caption(val caption: CallCaption) : CallEvent

    /** 通话结束 */
    data class Ended(val error: CallError? = null) : CallEvent
}

/**
 * 通话服务不可用时的占位实现。
 *
 * 没有服务端凭证时用它给出明确的错误，而不是让 UI 卡在「接通中」。
 */
object UnavailableCallService : CallService {

    override val isInCall: Boolean = false

    override suspend fun connect(chatSessionId: String, onEvent: (CallEvent) -> Unit) {
        onEvent(CallEvent.Ended(CallError.SERVICE))
    }

    override suspend fun hangUp() = Unit

    override suspend fun setMuted(muted: Boolean) = Unit
}
