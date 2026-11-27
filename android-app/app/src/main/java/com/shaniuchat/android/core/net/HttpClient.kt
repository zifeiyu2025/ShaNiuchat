package com.shaniuchat.android.core.net

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * 共享的 HTTP 客户端。
 *
 * 读超时设为 0（不限），因为语音合成是长连接流式返回，
 * 沿用对话流同样的策略。
 */
object HttpClient {

    val okHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
