package com.shaniuchat.android.core.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 录音相关的纯逻辑：WAV 封装与上滑取消判定。
 */
class VoiceInputTest {

    // ── WAV 封装 ──

    @Test
    fun `wav header starts with RIFF and WAVE`() {
        val wav = WavWriter.wrap(ByteArray(100), AudioRecorder.SAMPLE_RATE, AudioRecorder.CHANNELS)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
    }

    @Test
    fun `wav header declares pcm format with 16k mono 16bit`() {
        val wav = WavWriter.wrap(ByteArray(100), 16000, 1)
        fun le32(offset: Int) = (wav[offset].toInt() and 0xFF) or
            ((wav[offset + 1].toInt() and 0xFF) shl 8) or
            ((wav[offset + 2].toInt() and 0xFF) shl 16) or
            ((wav[offset + 3].toInt() and 0xFF) shl 24)

        fun le16(offset: Int) = (wav[offset].toInt() and 0xFF) or
            ((wav[offset + 1].toInt() and 0xFF) shl 8)

        assertEquals(16, le32(16))          // fmt 块长度
        assertEquals(1, le16(20))           // PCM
        assertEquals(1, le16(22))           // 声道数
        assertEquals(16000, le32(24))       // 采样率
        assertEquals(32000, le32(28))       // 字节率 = 16000 * 1 * 2
        assertEquals(2, le16(32))           // 块对齐
        assertEquals(16, le16(34))          // 位深
    }

    @Test
    fun `wav keeps pcm payload untouched`() {
        val pcm = ByteArray(64) { (it * 3).toByte() }
        val wav = WavWriter.wrap(pcm, 16000, 1)
        assertEquals(WavWriter.HEADER_SIZE + pcm.size, wav.size)
        assertArrayEquals(pcm, wav.copyOfRange(WavWriter.HEADER_SIZE, wav.size))
    }

    @Test
    fun `wav chunk sizes match payload length`() {
        val pcm = ByteArray(200)
        val wav = WavWriter.wrap(pcm, 16000, 1)
        fun le32(offset: Int) = (wav[offset].toInt() and 0xFF) or
            ((wav[offset + 1].toInt() and 0xFF) shl 8) or
            ((wav[offset + 2].toInt() and 0xFF) shl 16) or
            ((wav[offset + 3].toInt() and 0xFF) shl 24)

        assertEquals(36 + pcm.size, le32(4))  // RIFF 长度
        assertEquals(pcm.size, le32(40))       // data 长度
    }

    @Test
    fun `empty pcm still produces a valid header`() {
        val wav = WavWriter.wrap(ByteArray(0), 16000, 1)
        assertEquals(WavWriter.HEADER_SIZE, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
    }

    // ── 上滑取消判定 ──

    @Test
    fun `swipe below threshold keeps the recording`() {
        assertFalse(VoiceGesture.shouldCancel(0f))
        assertFalse(VoiceGesture.shouldCancel(-10f))
        assertFalse(VoiceGesture.shouldCancel(-71f))
    }

    @Test
    fun `swipe beyond threshold cancels the recording`() {
        assertTrue(VoiceGesture.shouldCancel(-72f))
        assertTrue(VoiceGesture.shouldCancel(-200f))
    }

    @Test
    fun `swiping down never cancels`() {
        assertFalse(VoiceGesture.shouldCancel(120f))
    }

    // ── 时长上限 ──

    @Test
    fun `max recording seconds matches server limit`() {
        assertEquals(120, AudioRecorder.MAX_SECONDS)
    }

    @Test
    fun `wav of a full length recording stays under the 8 MiB limit`() {
        val bytes = AudioRecorder.SAMPLE_RATE * AudioRecorder.MAX_SECONDS * 2
        assertTrue(bytes + WavWriter.HEADER_SIZE < 8 * 1024 * 1024)
    }
}
