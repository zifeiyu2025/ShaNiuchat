package com.shaniuchat.android.domain.archive

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

/**
 * 历史会话归档格式（deepseek_data-*.zip）。
 *
 * 结构与官方 DeepSeek / chat-demo 的 `export_format_version = 3` 一致：
 * ```
 * manifest.json                     首个条目，声明格式版本
 * chat_sessions/{session_id}.json   每个会话一个文件
 * chat_session_index.json           会话索引（位于全部会话 JSON 之后、图片之前）
 * chat_sessions/{id}_files/…        图片原件（可选）
 * ```
 * 时间一律 UTC RFC 3339（Z 结尾）；消息树用 `parent_id` 表达分支。
 */
object ArchiveFormat {
    const val EXPORT_FORMAT_VERSION = 3

    const val MANIFEST_PATH = "manifest.json"
    const val INDEX_PATH = "chat_session_index.json"

    fun sessionPath(sessionId: String): String = "chat_sessions/$sessionId.json"

    fun sessionFilesDir(sessionId: String): String = "chat_sessions/${sessionId}_files/"

    /** ZIP 条目名里的会话 id；不是会话文件则返回 null */
    fun parseSessionPath(path: String): String? =
        Regex("^chat_sessions/([^/]+)\\.json$").find(path)?.groupValues?.get(1)

    /**
     * 图片在 ZIP 里的条目名：`chat_sessions/{会话 id}_files/{附件 id}_{文件名}`。
     *
     * 与 chat-demo 的 `imagePath` 一致，官方与 chat-demo 都能识别。
     */
    fun imagePath(sessionId: String, fileId: String, fileName: String): String =
        "${sessionFilesDir(sessionId)}${safeName(fileId)}_${safeName(fileName)}"

    /** 图片条目名 → (会话 id, 文件名)；不是图片条目则返回 null */
    fun parseImagePath(path: String): Pair<String, String>? =
        Regex("^chat_sessions/([^/]+)_files/(.+)$").find(path)?.let {
            it.groupValues[1] to it.groupValues[2]
        }

    /** 路径分隔符映射为 _，空值、. 与 .. 映射为 unnamed */
    private fun safeName(name: String): String {
        val cleaned = name.replace(Regex("[/\\\\]"), "_")
        return if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") "unnamed" else cleaned
    }
}

/** manifest.json */
@Serializable
data class ArchiveManifest(
    val export_format_version: Int = ArchiveFormat.EXPORT_FORMAT_VERSION,
)

/** chat_session_index.json 的一项 */
@Serializable
data class ArchiveIndexEntry(
    val id: String,
    val title: String? = null,
    val pinned: Boolean = false,
    val message_count: Int = 0,
    val inserted_at: String,
    val updated_at: String,
)

/** chat_sessions/{id}.json */
@Serializable
data class ArchiveSession(
    val id: String,
    val title: String? = null,
    val pinned: Boolean = false,
    /** 用户当前停留的消息，会话内自增 id */
    val current_message_id: Int = 0,
    val inserted_at: String,
    val updated_at: String,
    val messages: List<ArchiveMessage> = emptyList(),
)

/** 会话内的一条消息 */
@Serializable
data class ArchiveMessage(
    val id: Int,
    /** null 表示该会话的第一条 */
    val parent_id: Int? = null,
    /** USER / ASSISTANT */
    val role: String,
    /** WIP / FINISHED / CONTENT_FILTER / FAILED / INCOMPLETE / CONTEXT_LENGTH_EXCEEDED / TIMEOUT */
    val status: String,
    val thinking_enabled: Boolean = false,
    val search_enabled: Boolean = false,
    val accumulated_token_usage: Int = 0,
    val inserted_at: String,
    val fragments: List<ArchiveFragment> = emptyList(),
)

/**
 * 内容片段。
 *
 * 官方用 `type` 字段区分，这里沿用同一判别字段名，保证导出的 zip 能被官方读取。
 */
@Serializable
@JsonClassDiscriminator("type")
sealed class ArchiveFragment {

    /** 用户的提问 */
    @Serializable
    @SerialName("REQUEST")
    data class Request(val content: String) : ArchiveFragment()

    /** 模型回答，引用标记已剥除 */
    @Serializable
    @SerialName("RESPONSE")
    data class Response(val content: String) : ArchiveFragment()

    /** 思考内容与耗时 */
    @Serializable
    @SerialName("THINK")
    data class Think(
        val content: String,
        val elapsed_secs: Int? = null,
    ) : ArchiveFragment()

    /** 服务端模板提示，不进入上下文 */
    @Serializable
    @SerialName("TEMPLATE_RESPONSE")
    data class TemplateResponse(val content: String) : ArchiveFragment()

    /** 附件元数据 */
    @Serializable
    @SerialName("FILE")
    data class File(val files: List<FileEntry> = emptyList()) : ArchiveFragment()

    /** 搜索片段 */
    @Serializable
    @SerialName("TOOL_SEARCH")
    data class ToolSearch(
        val queries: List<String> = emptyList(),
        val results: List<SearchResult> = emptyList(),
        val status: String = "FINISHED",
        val stage_id: Int? = null,
    ) : ArchiveFragment()

    /** 打开页面 */
    @Serializable
    @SerialName("TOOL_OPEN")
    data class ToolOpen(
        val status: String = "FINISHED",
        val url: String? = null,
        val title: String? = null,
        val snippet: String? = null,
        val site_name: String? = null,
        val published_at: String? = null,
    ) : ArchiveFragment()

    /** 页面内查找 */
    @Serializable
    @SerialName("TOOL_FIND")
    data class ToolFind(
        val status: String = "FINISHED",
        val pattern: String? = null,
    ) : ArchiveFragment()

    /** 阅读链接结果 */
    @Serializable
    @SerialName("READ_LINK")
    data class ReadLink(val results: List<ReadLinkResult> = emptyList()) : ArchiveFragment()
}

@Serializable
data class FileEntry(
    val id: String,
    val file_name: String,
    val file_size: Long = 0,
    val token_usage: Int? = null,
    val inserted_at: String,
    /** 图片在 ZIP 里的条目名；非图片为 null */
    val export_path: String? = null,
    val is_image: Boolean = false,
    val width: Int? = null,
    val height: Int? = null,
)

@Serializable
data class SearchResult(
    val url: String,
    val title: String,
    val snippet: String? = null,
    val published_at: String? = null,
    val site_name: String? = null,
    val site_icon: String? = null,
)

@Serializable
data class ReadLinkResult(
    val url: String? = null,
    val title: String? = null,
    val signature: String,
)
