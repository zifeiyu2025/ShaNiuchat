package com.shaniuchat.android.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 文本块里的引用来源（web_search_result_location） */
@Serializable
data class Citation(
    val url: String,
    val title: String? = null,
)

/** 搜索结果条目 */
@Serializable
data class SearchItem(
    val url: String,
    val title: String,
    val snippet: String? = null,
    val siteName: String? = null,
    val siteIcon: String? = null,
    val pageAge: String? = null,
)

/** 累计用量，四个字段齐全时才采信 */
@Serializable
data class Usage(
    val inputTokens: Int = 0,
    val cacheCreationInputTokens: Int = 0,
    val cacheReadInputTokens: Int = 0,
    val outputTokens: Int = 0,
)

/**
 * 回复内容块。
 *
 * 与 chat-demo 的 ReplyBlock 一一对应：
 * 只保存可展示的内容，客户端工具（tool_use）不落地，仅用于关闭续写能力。
 */
@Serializable
sealed interface ReplyBlock {

    @Serializable
    @SerialName("text")
    data class Text(
        val text: String,
        val citations: List<Citation> = emptyList(),
        /** 服务端模板提示，不进入上下文 */
        val isTemplate: Boolean = false,
    ) : ReplyBlock

    @Serializable
    @SerialName("thinking")
    data class Thinking(
        val thinking: String,
        val signature: String? = null,
        val startedAt: Long,
        val endedAt: Long? = null,
    ) : ReplyBlock

    @Serializable
    @SerialName("server_tool_use")
    data class ServerToolUse(
        val id: String,
        /** search / deep_search / read_link / image_search / deep_image_search */
        val kind: String,
        val name: String,
        /** action=search 时的查询词 */
        val query: String? = null,
        /** action=open_page / read_link 时的目标地址 */
        val url: String? = null,
        /** action=find_in_page 时的关键词 */
        val pattern: String? = null,
    ) : ReplyBlock

    @Serializable
    @SerialName("web_search_tool_result")
    data class WebSearchResult(
        val toolUseId: String,
        val kind: String,
        val items: List<SearchItem> = emptyList(),
        val errorCode: String? = null,
    ) : ReplyBlock

    @Serializable
    @SerialName("web_fetch_tool_result")
    data class WebFetchResult(
        val toolUseId: String,
        val kind: String,
        val url: String? = null,
        val title: String? = null,
        val errorCode: String? = null,
        val signature: String? = null,
    ) : ReplyBlock
}
