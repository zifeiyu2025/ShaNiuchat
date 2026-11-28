package com.shaniuchat.android.feature.call

import com.shaniuchat.android.domain.call.CallCaption
import com.shaniuchat.android.domain.call.CallEvent
import com.shaniuchat.android.domain.call.CallService
import com.shaniuchat.android.domain.call.CallStatus
import kotlinx.coroutines.delay

/**
 * 本地演示用的通话服务。
 *
 * 官方通话需要 TRTC 凭证与服务端信令，本应用暂时拿不到，
 * 用它把状态机跑通：接通 → 聆听 → 思考 → 结束。
 *
 * **仅用于本地演示与自动化测试**，不是真实通话。
 */
class DemoCallService : CallService {

    override val isInCall: Boolean = false

    override suspend fun connect(chatSessionId: String, onEvent: (CallEvent) -> Unit) {
        onEvent(CallEvent.StatusChanged(CallStatus.CONNECTING))
        delay(600)
        onEvent(CallEvent.Connected)
        delay(400)
        onEvent(CallEvent.StatusChanged(CallStatus.LISTENING))
        delay(1200)
        onEvent(CallEvent.Caption(CallCaption("你好，我听到了你的声音。")))
        delay(800)
        onEvent(CallEvent.StatusChanged(CallStatus.THINKING))
        delay(1000)
        onEvent(CallEvent.Caption(CallCaption("正在整理思路……", thinking = true)))
        delay(700)
        onEvent(CallEvent.StatusChanged(CallStatus.LISTENING))
    }

    override suspend fun hangUp() = Unit

    override suspend fun setMuted(muted: Boolean) = Unit
}
