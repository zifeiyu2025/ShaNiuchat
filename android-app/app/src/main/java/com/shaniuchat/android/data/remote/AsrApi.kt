package com.shaniuchat.android.data.remote

import com.shaniuchat.android.core.net.HttpClient
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * 语音识别（ASR）。
 *
 * 与 chat-demo 的 `services/api/speech.ts` 的 `transcribe` 完全一致：
 * - `POST {origin}/v1/tools/asr`，`Authorization: Bearer <key>`
 * - multipart 表单：字段名 `file`，文件名 `recording.wav`
 * - 音频为 WAV（单声道 16-bit PCM）或 Ogg Opus，时长不超过 120 秒、大小不超过 8 MiB
 * - 响应体：`{"text": "识别结果"}`
 *
 * 官方 App 走的是自有网关的 WebSocket（`/api/v0/asr/ws`），需要官方账号态，
 * 与本项目使用的接口基线不同，因此这里沿用 chat-demo 的 HTTP 通道。
 */
class AsrApi(
    private val client: OkHttpClient = HttpClient.okHttp,
) {

    /**
     * 提交录音并返回识别文本。
     *
     * @param wav WAV 数据（见 [com.shaniuchat.android.core.audio.WavWriter]）
     */
    fun transcribe(apiKey: String, wav: ByteArray): String {
        if (wav.isEmpty()) throw IOException("asr failed: empty audio")

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "recording.wav",
                wav.toRequestBody(WAV_MEDIA_TYPE),
            )
            .build()

        val request = Request.Builder()
            .url("${ApiConfig.TOOLS_BASE}/asr")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("asr failed: HTTP ${response.code} $raw")
            }
            val text = runCatching { JSONObject(raw).optString("text") }.getOrNull()
            if (text == null) throw IOException("asr failed: malformed response")
            return text
        }
    }

    companion object {
        private val WAV_MEDIA_TYPE = "audio/wav".toMediaType()
    }
}
