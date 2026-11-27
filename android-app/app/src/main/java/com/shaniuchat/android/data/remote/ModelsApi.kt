package com.shaniuchat.android.data.remote

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** 进程级 OkHttp 客户端 */
object HttpClient {
    val instance: OkHttpClient by lazy {
        OkHttpClient.Builder()
            // 取校验收敛的常见值；流式对话在 P3 会另建 readTimeout=0 的派生客户端
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}

/**
 * Key 校验。
 *
 * 端点取自 chat-demo 的 `client.ts:95` —— `GET {origin}/models`（**不是** `/v1/models`）。
 * 只判断是否 2xx，不解析响应体，避免引入 JSON 依赖。
 */
class ModelsApi(private val client: OkHttpClient = HttpClient.instance) {

    suspend fun verifyKey(apiKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${ApiConfig.ORIGIN}/models")
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) return@withContext Result.success(Unit)
                Result.failure(failureFor(response.code))
            }
        } catch (e: IOException) {
            Result.failure(ApiFailure.Network(e))
        }
    }

    private fun failureFor(code: Int): ApiFailure = when (code) {
        401, 403 -> ApiFailure.InvalidKey
        402 -> ApiFailure.InsufficientBalance
        413 -> ApiFailure.PayloadTooLarge
        429 -> ApiFailure.RateLimited
        in 500..599 -> ApiFailure.ServerBusy(code)
        else -> ApiFailure.Protocol(code, "unexpected status")
    }
}
