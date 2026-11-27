package com.shaniuchat.android.data.remote

import com.shaniuchat.android.BuildConfig

/** 接口地址与鉴权头约定，与 chat-demo 的 client.ts 保持一致 */
object ApiConfig {
    /** 构建期注入，见 app/build.gradle.kts 的 buildConfigField */
    const val ORIGIN: String = BuildConfig.API_ORIGIN

    /** Anthropic 兼容端点前缀 */
    const val ANTHROPIC_BASE: String = "$ORIGIN/anthropic/v1"

    /** 语音工具端点前缀 */
    const val TOOLS_BASE: String = "$ORIGIN/v1/tools"

    const val FILES_BETA = "files-api-2025-04-14"
}

/**
 * 请求失败的语义分类。
 *
 * 参考 chat-demo 的 `src/services/api/errors.ts`：401/402/413/429/5xx 各有对应文案，
 * 重试只对网络、限流、服务繁忙三类有意义。
 */
sealed class ApiFailure(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** Key 无效或已被删除 */
    data object InvalidKey : ApiFailure("invalid_key")

    /** 余额不足 */
    data object InsufficientBalance : ApiFailure("insufficient_balance")

    /** 请求过于频繁 */
    data object RateLimited : ApiFailure("rate_limited")

    /** 服务端 5xx */
    data class ServerBusy(val status: Int) : ApiFailure("server_busy_$status")

    /** 请求体过大（413） */
    data object PayloadTooLarge : ApiFailure("payload_too_large")

    /** 网络层失败（DNS、TLS、超时、连接中断） */
    data class Network(val reason: Throwable) : ApiFailure("network", reason)

    /** 响应不符合协议（状态码异常但非上述语义） */
    data class Protocol(val status: Int, val detail: String) : ApiFailure("protocol_$status: $detail")

    /** 流中返回的错误帧，随后连接关闭 */
    data class Stream(val detail: String) : ApiFailure("stream: $detail")

    /** 流在 message_stop 之前结束 */
    data object Interrupted : ApiFailure("interrupted")

    /** 是否值得自动重试 */
    val retryable: Boolean
        get() = this is Network || this is RateLimited || this is ServerBusy
}
