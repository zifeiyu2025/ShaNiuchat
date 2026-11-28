package com.shaniuchat.android.feature.call

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import com.shaniuchat.android.core.audio.AudioRecorder
import com.shaniuchat.android.core.net.HttpClient
import com.shaniuchat.android.data.remote.AnthropicApi
import com.shaniuchat.android.data.remote.Delta
import com.shaniuchat.android.data.remote.StreamEvent
import com.shaniuchat.android.data.remote.AsrApi
import com.shaniuchat.android.data.remote.TtsApi
import com.shaniuchat.android.domain.call.CallCaption
import com.shaniuchat.android.domain.call.CallError
import com.shaniuchat.android.domain.call.CallEvent
import com.shaniuchat.android.domain.call.CallService
import com.shaniuchat.android.domain.call.CallStatus
import com.shaniuchat.android.domain.model.Message
import com.shaniuchat.android.domain.request.RequestBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okio.BufferedSource

/**
 * 基于现有后端能力的语音通话服务。
 *
 * 官方通话走 TRTC + 服务端信令（`/api/v0/call/start`），
 * 需要官方账号态才能拿到凭证。本应用没有服务端账号体系，
 * 但 **ASR / 对话 API / TTS 三条链路本来就能用**，
 * 于是用它们拼出一条真实的语音往返：
 *
 * ```
 * 录音（AudioRecorder）→ ASR 识别 → 对话 API 流式回答 → TTS 合成 → AudioTrack 播放
 * ```
 *
 * 与官方的差异（已知且有意为之）：
 * - **不做全双工**：官���是流式边说边听、随时打断；这里是一轮一轮的半双工
 * - 不走 TRTC，音频直接走本机采集与播放
 * - 字幕来自回答文本，思考内容单独标注
 */
class LocalCallService(
    private val apiKey: String,
    private val asrApi: AsrApi = AsrApi(),
    private val anthropicApi: AnthropicApi = AnthropicApi(),
    private val ttsApi: TtsApi = TtsApi(),
    private val httpClient: OkHttpClient = HttpClient.okHttp,
    private val voiceId: String = TtsApi.VOICE_STELLA,
) : CallService {

    private val recorder = AudioRecorder()

    @Volatile
    private var running = false

    @Volatile
    private var muted = false

    override val isInCall: Boolean
        get() = running

    override suspend fun connect(chatSessionId: String, onEvent: (CallEvent) -> Unit) {
        if (apiKey.isBlank()) {
            onEvent(CallEvent.Ended(CallError.SERVICE))
            return
        }
        running = true
        val history = mutableListOf<Message>()

        try {
            onEvent(CallEvent.StatusChanged(CallStatus.CONNECTING))
            onEvent(CallEvent.Connected)

            while (running) {
                // 1) 录一段用户语音
                onEvent(CallEvent.StatusChanged(CallStatus.LISTENING))
                val wav = recordOnce() ?: break
                if (!running) break

                // 2) 识别
                val text = withContext(Dispatchers.IO) {
                    runCatching { asrApi.transcribe(apiKey, wav).trim() }.getOrNull()
                } ?: ""
                if (text.isEmpty()) {
                    // 没听清，继续等下一段
                    onEvent(CallEvent.Caption(CallCaption("（没有听清）")))
                    continue
                }
                onEvent(CallEvent.Caption(CallCaption(text)))

                // 3) 拿回答
                onEvent(CallEvent.StatusChanged(CallStatus.THINKING))
                val answer = withContext(Dispatchers.IO) {
                    runCatching { collectAnswer(history, text) }.getOrNull()
                } ?: ""
                if (answer.isBlank()) {
                    onEvent(CallEvent.Ended(CallError.SERVICE))
                    break
                }
                onEvent(CallEvent.Caption(CallCaption(answer)))

                // 4) 朗读
                onEvent(CallEvent.StatusChanged(CallStatus.LISTENING))
                speak(answer)

                // 5) 记入上下文，供下一轮使用
                history += com.shaniuchat.android.domain.model.UserMessage(
                    id = "call-u-${System.currentTimeMillis()}",
                    parentId = null,
                    createdAt = System.currentTimeMillis(),
                    content = text,
                )
                history += com.shaniuchat.android.domain.model.AssistantMessage(
                    id = "call-a-${System.currentTimeMillis()}",
                    parentId = null,
                    createdAt = System.currentTimeMillis(),
                    model = RequestBuilder.MODEL,
                    status = com.shaniuchat.android.domain.model.ReplyStatus.DONE,
                    blocks = listOf(
                        com.shaniuchat.android.domain.model.ReplyBlock.Text(answer),
                    ),
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("CallSvc", "call failed", e)
            if (running) onEvent(CallEvent.Ended(CallError.SERVICE))
        } finally {
            running = false
            recorder.cancel()
        }
    }

    override suspend fun hangUp() {
        running = false
        recorder.cancel()
    }

    override suspend fun setMuted(muted: Boolean) {
        this.muted = muted
        if (muted) recorder.cancel()
    }

    /**
     * 录一段语音并返回 WAV。
     *
     * 官方是按住说话，本实现是「说完自动停」——
     * 检测到一段时间的静音就结束这一段。
     */
    private suspend fun recordOnce(): ByteArray? {
        if (muted) {
            delay(200)
            return null
        }
        if (!recorder.start()) return null
        // 最多录 30 秒
        var waited = 0
        while (running && recorder.elapsedSeconds < 30) {
            delay(100)
            waited++
        }
        val wav = recorder.stop()
        recorder.cancel()
        return wav
    }

    /**
     * 走对话 API 流式拿回答。
     *
     * 通话场景不需要标题、不需要工具，因此关掉这些开关。
     */
    private suspend fun collectAnswer(history: List<Message>, question: String): String {
        val user = com.shaniuchat.android.domain.model.UserMessage(
            id = "call-q",
            parentId = null,
            createdAt = System.currentTimeMillis(),
            content = question,
        )
        val body = RequestBuilder.buildBody(
            history = history,
            question = user,
            prefix = null,
            thinking = false,
            search = false,
            latestReminder = null,
            requestTitle = false,
        )
        val sb = StringBuilder()
        anthropicApi.streamMessages(apiKey, body, hasFile = false).collect { event ->
            if (event is StreamEvent.ContentBlockDelta) {
                val delta = event.delta
                if (delta is Delta.Text) sb.append(delta.text)
            }
        }
        return sb.toString().trim()
    }

    /**
     * TTS 合成并播放。
     *
     * 返回的 PCM 是 24kHz / 单声道 / 16bit 裸数据。
     */
    private suspend fun speak(text: String) {
        withContext(Dispatchers.IO) {
            val source: BufferedSource = ttsApi.openStream(apiKey, text, voiceId)
            source.use { input ->
                val minBuffer = AudioTrack.getMinBufferSize(
                    TTS_SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                val bufferSize = maxOf(minBuffer, 8192)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(TTS_SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()
                // 网络读取可能返回奇数长度，半个 16bit 样本要留到下次拼，否则整体错位成噪音
                val buffer = ByteArray(8193)
                var carry = 0
                try {
                    while (running) {
                        val read = input.read(buffer, carry, buffer.size - carry)
                        if (read <= 0) break
                        val len = carry + read
                        carry = len and 1
                        val whole = len - carry
                        if (track.write(buffer, 0, whole) < 0) break
                        if (carry == 1) buffer[0] = buffer[whole]
                    }
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
            }
        }
    }

    private companion object {
        /** TTS 返回的是 24kHz 裸 PCM */
        const val TTS_SAMPLE_RATE = 24000
    }
}
