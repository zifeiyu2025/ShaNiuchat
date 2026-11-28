package com.shaniuchat.android.feature.call

import com.shaniuchat.android.domain.call.CallCaption
import com.shaniuchat.android.domain.call.CallError
import com.shaniuchat.android.domain.call.CallEvent
import com.shaniuchat.android.domain.call.CallService
import com.shaniuchat.android.domain.call.CallStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * 通话状态机的流转测试。
 *
 * 注意：通话时长由 ViewModel 里一个**永不结束**的计时协程推进，
 * 所以不能用 `advanceUntilIdle()`（会挂死），只能用 `runCurrent()` / `advanceTimeBy()`；
 * 每个用例结束前也要先 `hangUp()` 停掉计时器。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CallViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** 记录收到的全部事件，供测试断言 */
    private class RecordingService : CallService {
        val events = mutableListOf<CallEvent>()
        var hangUpCalled = false
        var mutedValue: Boolean? = null
        override val isInCall: Boolean = false

        override suspend fun connect(chatSessionId: String, onEvent: (CallEvent) -> Unit) {
            events += CallEvent.StatusChanged(CallStatus.CONNECTING)
            onEvent(CallEvent.Connected)
            onEvent(CallEvent.Caption(CallCaption("你好")))
            onEvent(CallEvent.StatusChanged(CallStatus.THINKING))
        }

        override suspend fun hangUp() {
            hangUpCalled = true
        }

        override suspend fun setMuted(muted: Boolean) {
            mutedValue = muted
        }
    }

    /**
     * 建一个 ViewModel 跑用例，结束后统一挂断（停掉计时器）。
     */
    private fun callTest(
        service: CallService,
        body: suspend TestScope.(CallViewModel) -> Unit,
    ) = runTest {
        val vm = CallViewModel(service)
        try {
            body(vm)
        } finally {
            vm.hangUp()
        }
    }

    @Test
    fun startCallMovesToConnecting() = callTest(RecordingService()) { vm ->
        vm.startCall(hasPermission = true)
        assertEquals(CallStatus.CONNECTING, vm.session.value.status)
    }

    @Test
    fun missingPermissionGoesToError() = callTest(RecordingService()) { vm ->
        vm.startCall(hasPermission = false)
        assertEquals(CallStatus.ERROR, vm.session.value.status)
        assertEquals(CallError.PERMISSION_DENIED, vm.session.value.error)
    }

    @Test
    fun connectedEventEntersListening() = callTest(RecordingService()) { vm ->
        vm.startCall(hasPermission = true)
        runCurrent()
        assertEquals(CallStatus.THINKING, vm.session.value.status)
    }

    @Test
    fun captionsAccumulate() = callTest(RecordingService()) { vm ->
        vm.startCall(hasPermission = true)
        runCurrent()
        assertEquals(1, vm.session.value.captions.size)
        assertEquals("你好", vm.session.value.captions.first().text)
    }

    @Test
    fun hangUpEndsCall() = callTest(RecordingService()) { vm ->
        vm.startCall(hasPermission = true)
        runCurrent()
        vm.hangUp()
        runCurrent()
        assertEquals(CallStatus.ENDED, vm.session.value.status)
    }

    @Test
    fun toggleMuteFlipsState() {
        val service = RecordingService()
        callTest(service) { vm ->
            vm.startCall(hasPermission = true)
            runCurrent()
            vm.toggleMute()
            assertTrue(vm.session.value.muted)
            vm.toggleMute()
            assertFalse(vm.session.value.muted)
            runCurrent()
            assertEquals(false, service.mutedValue)
        }
    }

    @Test
    fun redialRestartsCall() = callTest(RecordingService()) { vm ->
        vm.startCall(hasPermission = true)
        runCurrent()
        vm.hangUp()
        runCurrent()
        vm.redial(hasPermission = true)
        runCurrent()
        assertEquals(CallStatus.THINKING, vm.session.value.status)
    }

    @Test
    fun elapsedSecondsAdvances() = callTest(RecordingService()) { vm ->
        vm.startCall(hasPermission = true)
        runCurrent()
        advanceTimeBy(3100)
        runCurrent()
        assertTrue(vm.session.value.elapsedSeconds >= 2)
    }

    @Test
    fun errorEventMarksError() = callTest(
        object : CallService {
            override val isInCall = false
            override suspend fun connect(chatSessionId: String, onEvent: (CallEvent) -> Unit) {
                onEvent(CallEvent.Ended(CallError.NETWORK))
            }

            override suspend fun hangUp() = Unit
            override suspend fun setMuted(muted: Boolean) = Unit
        },
    ) { vm ->
        vm.startCall(hasPermission = true)
        runCurrent()
        assertEquals(CallStatus.ERROR, vm.session.value.status)
        assertEquals(CallError.NETWORK, vm.session.value.error)
    }

    @Test
    fun normalEndMarksEnded() = callTest(
        object : CallService {
            override val isInCall = false
            override suspend fun connect(chatSessionId: String, onEvent: (CallEvent) -> Unit) {
                onEvent(CallEvent.Ended(null))
            }

            override suspend fun hangUp() = Unit
            override suspend fun setMuted(muted: Boolean) = Unit
        },
    ) { vm ->
        vm.startCall(hasPermission = true)
        runCurrent()
        assertEquals(CallStatus.ENDED, vm.session.value.status)
        assertNull(vm.session.value.error)
    }
}
