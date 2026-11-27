package com.shaniuchat.android.data.remote

import com.shaniuchat.android.core.net.HttpClient
import java.io.File
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject

/**
 * 文件上传（Anthropic Files API）。
 *
 * 与 chat-demo 的 `client.ts uploadFile` 完全一致：
 * - `POST {origin}/anthropic/v1/files`
 * - 头：`x-api-key` + `anthropic-beta: files-api-2025-04-14`
 * - 表单：`purpose`（图片不传）必须在 `file` 之前
 * - 图片不传 purpose；PDF / Word / PPT 用 `rich_layout_recognition`（版面解析），
 *   其余用 `user_data`
 */
class FilesApi(
    private val client: OkHttpClient = HttpClient.okHttp,
) {

    /** 上传并返回 file_id */
    fun upload(apiKey: String, file: File, mimeType: String, isImage: Boolean): String {
        val purpose = if (isImage) null else purposeFor(file.name)

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
        if (purpose != null) {
            body.addFormDataPart("purpose", purpose)
        }
        body.addFormDataPart(
            "file",
            file.name,
            file.asRequestBody(mimeType.toMediaTypeOrNull()),
        )

        val request = Request.Builder()
            .url("${ApiConfig.ANTHROPIC_BASE}/files")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-beta", ApiConfig.FILES_BETA)
            .post(body.build())
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw java.io.IOException("upload failed: HTTP ${response.code} $raw")
            }
            val id = JSONObject(raw).optString("id")
            if (id.isBlank()) throw java.io.IOException("upload failed: no id in response")
            return id
        }
    }

    /** 删除已上传的文件 */
    fun delete(apiKey: String, fileId: String) {
        val request = Request.Builder()
            .url("${ApiConfig.ANTHROPIC_BASE}/files/$fileId")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-beta", ApiConfig.FILES_BETA)
            .delete()
            .build()
        runCatching { client.newCall(request).execute().use { } }
    }

    companion object {
        /** 需要版面解析的扩展名 */
        private val LAYOUT_RECOGNITION_EXTS = setOf("pdf", "doc", "docx", "ppt", "pptx")

        fun purposeFor(name: String): String {
            val ext = name.substringAfterLast('.', "").lowercase()
            return if (ext in LAYOUT_RECOGNITION_EXTS) "rich_layout_recognition" else "user_data"
        }
    }
}
