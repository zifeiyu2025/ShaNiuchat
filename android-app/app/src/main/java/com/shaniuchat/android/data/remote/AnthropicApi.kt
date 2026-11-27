package com.shaniuchat.android.data.remote

import com.shaniuchat.android.core.net.SseEvent
import com.shaniuchat.android.core.net.SseParser
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 对话流式接口。
 *
 * 端点与语义对照 chat-demo 的 `client.ts:streamMessage`：
 * 收到 message_stop 即结束；流提前结束且没有 message_stop 判为 interrupted。
 *
 * 读超时设为 0（对齐源实现「无请求超时」），但连接超时与首包看护仍保留，
 * 避免网络半死时永久挂起。
 */
class AnthropicApi(
    private val client: OkHttpClient = streamingClient(),
) {

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun streamingClient(): OkHttpClient = HttpClient.instance.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            // 流式响应会长时间无数据（思考阶段），读超时交给外部看护
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }

    fun streamMessages(
        apiKey: String,
        body: JsonObject,
        hasFile: Boolean = false,
    ): Flow<StreamEvent> = flow {
        val request = Request.Builder()
            .url("${ApiConfig.ANTHROPIC_BASE}/messages")
            .header("x-api-key", apiKey)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .apply {
                if (hasFile) header("anthropic-beta", ApiConfig.FILES_BETA)
            }
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()

        val call = client.newCall(request)
        val context = currentCoroutineContext()

        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw failureFor(response.code, response.body?.string().orEmpty())
                }

                val contentType = response.header("Content-Type").orEmpty()
                if (!contentType.contains("text/event-stream")) {
                    throw ApiFailure.Protocol(response.code, "unexpected content-type: $contentType")
                }

                val source = response.body?.source()
                    ?: throw ApiFailure.Protocol(response.code, "empty body")

                val parser = SseParser()
                val buffer = ByteArray(8192)

                while (true) {
                    val read = try {
                        source.read(buffer)
                    } catch (e: IOException) {
                        // 主动取消时按中断处理，由上层决定收尾状态
                        context.ensureActive()
                        throw ApiFailure.Network(e)
                    }
                    if (read == -1) break

                    parser.feed(buffer, 0, read).forEach { sse ->
                        val event = mapOrThrow(sse) ?: return@forEach
                        emit(event)
                        if (event is StreamEvent.MessageStop) return@flow
                    }
                }

                // 循环正常结束却没有 message_stop
                throw ApiFailure.Interrupted
            }
        } finally {
            // Flow 被取消（用户停止）时释放连接
            if (!context.isActive) call.cancel()
        }
    }.flowOn(Dispatchers.IO)   // OkHttp 的阻塞读取必须在 IO 线程，否则触发 NetworkOnMainThreadException

    /** 解析单个 SSE 帧；错误帧直接抛出，其余不可识别事件丢弃 */
    private fun mapOrThrow(sse: SseEvent): StreamEvent? {
        val payloadText = sse.data
        if (payloadText.isBlank()) return null

        val element = runCatching { Json.parseToJsonElement(payloadText) }.getOrNull()

        // 服务端错误帧：{"error":{"message":"..."}}
        val errorMessage = (element as? JsonObject)
            ?.get("error")
            ?.let { runCatching { it.jsonObject["message"]?.jsonPrimitive?.content }.getOrNull() }
        if (!errorMessage.isNullOrEmpty()) {
            throw ApiFailure.Stream(errorMessage)
        }
        if (sse.event == "error") {
            throw ApiFailure.Stream(payloadText)
        }

        return StreamEventMapper.map(payloadText)
    }

    private fun failureFor(status: Int, rawBody: String): ApiFailure {
        val message = runCatching {
            Json.parseToJsonElement(rawBody)
                .jsonObject["error"]
                ?.jsonObject
                ?.get("message")
                ?.jsonPrimitive
                ?.content
        }.getOrNull() ?: rawBody.take(200)

        return when (status) {
            401, 403 -> ApiFailure.InvalidKey
            402 -> ApiFailure.InsufficientBalance
            413 -> ApiFailure.PayloadTooLarge
            429 -> ApiFailure.RateLimited
            in 500..599 -> ApiFailure.ServerBusy(status)
            else -> ApiFailure.Protocol(status, message)
        }
    }
}
