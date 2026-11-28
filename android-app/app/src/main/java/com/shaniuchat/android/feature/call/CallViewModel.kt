package com.shaniuchat.android.feature.call

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shaniuchat.android.domain.call.CallError
import com.shaniuchat.android.domain.call.CallEvent
import com.shaniuchat.android.domain.call.CallService
import com.shaniuchat.android.domain.call.CallSession
import com.shaniuchat.android.domain.call.CallStatus
import com.shaniuchat.android.domain.call.UnavailableCallService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 实时语音通话的状态机。
 *
 * 界面只读 [session]，所有状态变化都由这里的动作驱动，
 * 便于将来把 TRTC 的回调直接映射进来。
 */
class CallViewModel(
    private val serviceProvider: suspend () -> CallService = { UnavailableCallService },
) : ViewModel() {

    /** 直接注入已构造好的服务（测试与本地演示用） */
    constructor(service: CallService) : this({ service })

    /** 真实服务延迟创建 —— 需要先读到 API Key 与音色设置 */
    private var service: CallService? = null

    private suspend fun requireService(): CallService =
        service ?: serviceProvider().also { service = it }

    private val _session = MutableStateFlow(CallSession())
    val session: StateFlow<CallSession> = _session.asStateFlow()

    private var callJob: Job? = null
    private var tickJob: Job? = null

    /**
     * 发起通话。
     *
     * @param hasPermission 麦克风权限是否已授予
     */
    fun startCall(hasPermission: Boolean, chatSessionId: String? = null) {
        if (_session.value.isActive) return
        if (!hasPermission) {
            _session.value = CallSession(
                status = CallStatus.ERROR,
                error = CallError.PERMISSION_DENIED,
            )
            return
        }
        _session.value = CallSession(status = CallStatus.CONNECTING)
        callJob = viewModelScope.launch {
            requireService().connect(chatSessionId.orEmpty()) { event -> onEvent(event) }
        }
        startTicking()
    }

    /** 挂断 */
    fun hangUp() {
        callJob?.cancel()
        callJob = null
        stopTicking()
        viewModelScope.launch { service?.hangUp() }
        val ended = _session.value
        if (ended.status != CallStatus.ERROR) {
            _session.value = ended.copy(status = CallStatus.ENDED)
        }
    }

    /** 静音切换 */
    fun toggleMute() {
        val next = !_session.value.muted
        _session.value = _session.value.copy(muted = next)
        viewModelScope.launch { service?.setMuted(next) }
    }

    /** 重拨 */
    fun redial(hasPermission: Boolean) {
        _session.value = CallSession()
        startCall(hasPermission)
    }

    private fun onEvent(event: CallEvent) {
        when (event) {
            is CallEvent.Connected -> {
                _session.value = _session.value.copy(status = CallStatus.LISTENING)
            }

            is CallEvent.StatusChanged -> {
                _session.value = _session.value.copy(status = event.status)
            }

            is CallEvent.Caption -> {
                _session.value = _session.value.copy(
                    captions = _session.value.captions + event.caption,
                )
            }

            is CallEvent.Ended -> {
                stopTicking()
                callJob = null
                _session.value = _session.value.copy(
                    status = if (event.error == null) CallStatus.ENDED else CallStatus.ERROR,
                    error = event.error,
                )
            }
        }
    }

    /** 每秒推进一次通话时长 */
    private fun startTicking() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val current = _session.value
                if (!current.isActive) continue
                _session.value = current.copy(elapsedSeconds = current.elapsedSeconds + 1)
            }
        }
    }

    private fun stopTicking() {
        tickJob?.cancel()
        tickJob = null
    }

    override fun onCleared() {
        super.onCleared()
        callJob?.cancel()
        tickJob?.cancel()
    }
}
