package com.shaniuchat.android.core.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream

/**
 * 麦克风采集。
 *
 * 与 chat-demo 的 `recorder.ts` 对齐：16kHz、单声道、16-bit PCM，
 * 服务端 ASR 直接吃 WAV。
 *
 * 采集在独立线程里跑，主线程只读状态；[stop] 之后线程会在下一次循环里自行退出。
 */
class AudioRecorder {

    private var record: AudioRecord? = null
    private var worker: Thread? = null

    @Volatile
    private var running = false

    @Volatile
    private var startedAt = 0L

    private val pcm = ByteArrayOutputStream()

    /** 最近若干个采样点的振幅（0..1），供界面画波形 */
    private val levels = ArrayDeque<Float>()

    /** 是否已启动过且未释放 */
    val isRecording: Boolean get() = running

    /** 已经录了多少秒 */
    val elapsedSeconds: Int
        get() = if (startedAt == 0L) 0 else ((System.currentTimeMillis() - startedAt) / 1000L).toInt()

    /** 当前振幅 0..1；无数据时为 0 */
    val amplitude: Float get() = synchronized(levels) { levels.lastOrNull() ?: 0f }

    /** 波形采样点（0..1），最近的排在最后 */
    fun levelSnapshot(): List<Float> = synchronized(levels) { levels.toList() }

    /**
     * 开始采集。麦克风被占用或权限缺失时返回 false。
     */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) return false
        val bufferSize = maxOf(minBuffer * 2, 4096)

        val created = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
            )
        } catch (e: Exception) {
            null
        } ?: return false

        if (created.state != AudioRecord.STATE_INITIALIZED) {
            created.release()
            return false
        }

        pcm.reset()
        synchronized(levels) { levels.clear() }
        record = created
        startedAt = System.currentTimeMillis()
        running = true

        worker = Thread({
            val chunk = ByteArray(bufferSize)
            while (running) {
                val read = try {
                    created.read(chunk, 0, chunk.size)
                } catch (e: Exception) {
                    android.util.Log.e("AudioRecorder", "read failed", e)
                    -1
                }
                if (read <= 0) {
                    if (read < 0) {
                        android.util.Log.e("AudioRecorder", "read error code=$read")
                        break
                    }
                    continue
                }
                pcm.write(chunk, 0, read)
                pushLevel(chunk, read)
            }
        }, "audio-recorder").apply {
            isDaemon = true
            start()
        }
        try {
            created.startRecording()
        } catch (e: Exception) {
            android.util.Log.e("AudioRecorder", "startRecording failed", e)
            release()
            return false
        }
        return true
    }

    /**
     * 停止采集并返回 WAV 数据；没有采到任何声音时返回 null。
     */
    fun stop(): ByteArray? {
        if (!running && record == null) return null
        running = false
        try {
            record?.stop()
        } catch (e: Exception) {
            // 未成功启动时 stop 会抛异常，忽略即可
        }
        worker?.join(500)
        worker = null
        release()
        val data = pcm.toByteArray()
        pcm.reset()
        startedAt = 0L
        if (data.isEmpty()) return null
        return WavWriter.wrap(data, SAMPLE_RATE, CHANNELS)
    }

    /** 放弃本次录音并释放麦克风 */
    fun cancel() {
        running = false
        try {
            record?.stop()
        } catch (e: Exception) {
            // 同上
        }
        worker?.join(300)
        worker = null
        release()
        pcm.reset()
        startedAt = 0L
        synchronized(levels) { levels.clear() }
    }

    private fun release() {
        record?.release()
        record = null
    }

    /**
     * 由 16-bit PCM 估算一帧的振幅，归一化到 0..1。
     *
     * 先去掉直流偏置再算均方根：某些设备（以及模拟器）会返回带直流偏置的
     * 静音数据，直接算 RMS 会得到满格，波形就成了一堵墙。
     */
    private fun pushLevel(buffer: ByteArray, length: Int) {
        var count = 0
        var sum = 0.0
        var i = 0
        while (i + 1 < length) {
            val sample = (buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)
            sum += sample.toDouble()
            count++
            i += 2
        }
        if (count == 0) return
        val mean = sum / count

        var acc = 0.0
        i = 0
        while (i + 1 < length) {
            val sample = (buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)
            val centered = sample - mean
            acc += centered * centered
            i += 2
        }
        val rms = Math.sqrt(acc / count.coerceAtLeast(1)) / 32768.0
        val level = rms.coerceIn(0.0, 1.0).toFloat()
        synchronized(levels) {
            levels.addLast(level)
            while (levels.size > MAX_LEVELS) levels.removeFirst()
        }
    }

    companion object {
        /** ASR 期望的采样率，与 chat-demo 一致 */
        const val SAMPLE_RATE = 16000

        const val CHANNELS = 1

        /** 单次录音时长上限 120 秒（服务端限制） */
        const val MAX_SECONDS = 120

        /** 波形保留的采样点数 */
        const val MAX_LEVELS = 48
    }
}

/**
 * 把裸 PCM 包成 WAV（RIFF/WAVE，16-bit PCM）。
 *
 * 独立成对象是为了能直接做单元测试。
 */
object WavWriter {

    /** 标准 44 字节 WAV 头 */
    const val HEADER_SIZE = 44

    /**
     * [pcm] 是单声道 16-bit 小端 PCM 裸数据。
     */
    fun wrap(pcm: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val byteRate = sampleRate * channels * 2
        val blockAlign = channels * 2
        val out = ByteArray(HEADER_SIZE + pcm.size)
        var i = 0

        fun ascii(text: String) {
            text.forEach { ch -> out[i++] = ch.code.toByte() }
        }

        fun le32(value: Int) {
            out[i++] = (value and 0xFF).toByte()
            out[i++] = ((value shr 8) and 0xFF).toByte()
            out[i++] = ((value shr 16) and 0xFF).toByte()
            out[i++] = ((value shr 24) and 0xFF).toByte()
        }

        fun le16(value: Int) {
            out[i++] = (value and 0xFF).toByte()
            out[i++] = ((value shr 8) and 0xFF).toByte()
        }

        ascii("RIFF")
        le32(36 + pcm.size)
        ascii("WAVE")
        ascii("fmt ")
        le32(16)              // fmt 块长度
        le16(1)               // PCM
        le16(channels)
        le32(sampleRate)
        le32(byteRate)
        le16(blockAlign)
        le16(16)              // 位深
        ascii("data")
        le32(pcm.size)

        System.arraycopy(pcm, 0, out, HEADER_SIZE, pcm.size)
        return out
    }
}
