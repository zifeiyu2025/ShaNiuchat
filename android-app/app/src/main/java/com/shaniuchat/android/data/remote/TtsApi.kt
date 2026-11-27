package com.shaniuchat.android.data.remote

import com.shaniuchat.android.core.net.HttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSource
import java.io.IOException

/**
 * 语音合成（TTS）。
 *
 * 与 chat-demo 的 `speech.ts` 完全一致：
 * - `POST {origin}/v1/tools/tts`，`Authorization: Bearer <key>`
 * - body：`{ text, voice_id, format: "pcm", filter_markdown: true }`
 * - 返回**裸 PCM**：24kHz、单声道、16-bit 小端
 *
 * 服务端默认过滤代码块、表格、引用标记与长公式，
 * 因此朗读内容与界面所见会略有差异，这是官方同款行为。
 */
class TtsApi(
    private val client: OkHttpClient = HttpClient.okHttp,
) {

    /** 打开合成流。调用方负责关闭 [BufferedSource]。 */
    fun openStream(apiKey: String, text: String, voiceId: String = VOICE_STELLA): BufferedSource {
        val payload = buildString {
            append("{")
            append("\"text\":").append(jsonString(text)).append(',')
            append("\"voice_id\":").append(jsonString(voiceId)).append(',')
            append("\"format\":\"pcm\",")
            append("\"filter_markdown\":true")
            append("}")
        }
        val request = Request.Builder()
            .url("${ApiConfig.TOOLS_BASE}/tts")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            response.close()
            throw IOException("TTS failed: HTTP ${response.code}")
        }
        val body = response.body ?: throw IOException("TTS failed: empty body")
        return body.source()
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        value.forEach { c ->
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c < ' ') sb.append("\\u%04x".format(c.code)) else sb.append(c)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    companion object {
        /** TTS 输出的裸 PCM 参数，与 chat-demo 的 TTS_SAMPLE_RATE 一致 */
        const val SAMPLE_RATE = 24000

        const val VOICE_STELLA = "stella"
        const val VOICE_TIDE = "tide"

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
