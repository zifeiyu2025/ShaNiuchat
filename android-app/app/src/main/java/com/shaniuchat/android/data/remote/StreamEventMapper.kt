package com.shaniuchat.android.data.remote

import com.shaniuchat.android.domain.model.Citation
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.SearchItem
import com.shaniuchat.android.domain.model.Usage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 流事件映射。
 *
 * 逐条对照 chat-demo 的 `parseEvent.ts`：只校验消费所需字段，
 * 任何不合规的事件返回 null 并被丢弃，不能因为未知字段中断整条流。
 */
object StreamEventMapper {

    private val json = Json { ignoreUnknownKeys = true }

    private val TOOL_KINDS = setOf("search", "deep_search", "read_link", "image_search", "deep_image_search")
    private val TOOL_NAMES = setOf("deepseek_web_search", "deepseek_read_url")
    private val STOP_REASONS = setOf("end_turn", "max_tokens", "tool_use", "refusal")

    fun map(data: String): StreamEvent? {
        val root = runCatching { json.parseToJsonElement(data) }.getOrNull() as? JsonObject ?: return null
        return when (root.str("type")) {
            "message_start" -> {
                val message = root.obj("message") ?: return null
                StreamEvent.MessageStart(readUsage(message["usage"]))
            }

            "content_block_start" -> {
                val index = root.index() ?: return null
                val blockObj = root.obj("content_block") ?: return null
                when (blockObj.str("type")) {
                    "tool_use" -> StreamEvent.ContentBlockStart(index, null, isClientTool = true)
                    else -> {
                        val block = readBlock(blockObj) ?: return null
                        StreamEvent.ContentBlockStart(index, block)
                    }
                }
            }

            "content_block_delta" -> {
                val index = root.index() ?: return null
                val delta = readDelta(root.obj("delta") ?: return null) ?: return null
                StreamEvent.ContentBlockDelta(index, delta)
            }

            "content_block_stop" -> {
                val index = root.index() ?: return null
                StreamEvent.ContentBlockStop(index)
            }

            "message_delta" -> {
                val delta = root.obj("delta") ?: return null
                val stopReason = delta.str("stop_reason") ?: return null
                if (stopReason !in STOP_REASONS) return null
                StreamEvent.MessageDelta(
                    stopReason = stopReason,
                    title = delta.str("title"),
                    usage = readUsage(root["usage"]),
                )
            }

            "message_stop" -> StreamEvent.MessageStop

            else -> null
        }
    }

    private fun readBlock(value: JsonObject): ReplyBlock? {
        return when (value.str("type")) {
        "text" -> {
            val text = value.str("text") ?: return null
            val citations = value.arr("citations")
                ?.mapNotNull { readCitation(it) }
                ?: emptyList()
            ReplyBlock.Text(text = text, citations = citations)
        }

        "thinking" -> {
            val thinking = value.str("thinking") ?: return null
            ReplyBlock.Thinking(
                thinking = thinking,
                signature = value.str("signature"),
                startedAt = 0L, // 由累加器在落地时补当前时间
            )
        }

        "server_tool_use" -> {
            val id = value.str("id") ?: return null
            val kind = value.str("kind") ?: return null
            val name = value.str("name") ?: return null
            if (kind !in TOOL_KINDS || name !in TOOL_NAMES) return null
            val input = value.obj("input") ?: return null
            when (val action = input.str("action")) {
                "search" -> {
                    val queries = input.arr("queries") ?: return null
                    val query = queries.mapNotNull { (it as? JsonPrimitive)?.stringOrNull() }
                    if (query.size != queries.size) return null
                    ReplyBlock.ServerToolUse(
                        id = id,
                        kind = kind,
                        name = name,
                        query = query.joinToString(" "),
                    )
                }

                "open_page", "read_link" -> {
                    val url = input.str("url") ?: return null
                    ReplyBlock.ServerToolUse(id = id, kind = kind, name = name, url = url)
                }

                "find_in_page" -> {
                    val url = input.str("url") ?: return null
                    val pattern = input.str("pattern") ?: return null
                    ReplyBlock.ServerToolUse(
                        id = id,
                        kind = kind,
                        name = name,
                        url = url,
                        pattern = pattern,
                    )
                }

                else -> null
            }
        }

        "web_search_tool_result" -> {
            val toolUseId = value.str("tool_use_id") ?: return null
            val kind = value.str("kind") ?: return null
            if (kind !in setOf("search", "deep_search", "image_search", "deep_image_search")) return null
            val content = value.arr("content") ?: return null

            var errorCode: String? = null
            val items = mutableListOf<SearchItem>()
            content.forEach { element ->
                val item = element as? JsonObject ?: return@forEach
                when (item.str("type")) {
                    "web_search_tool_result_error" -> {
                        val code = item.str("error_code") ?: return@forEach
                        errorCode = code
                    }

                    "web_search_result" -> {
                        val url = item.str("url") ?: return@forEach
                        val title = item.str("title") ?: return@forEach
                        items += SearchItem(
                            url = url,
                            title = title,
                            snippet = item.str("snippet"),
                            siteName = item.str("site_name"),
                            siteIcon = item.str("site_icon"),
                            pageAge = item.str("page_age"),
                        )
                    }

                    else -> return@forEach
                }
            }
            ReplyBlock.WebSearchResult(
                toolUseId = toolUseId,
                kind = kind,
                items = items,
                errorCode = errorCode,
            )
        }

        "web_fetch_tool_result" -> {
            val toolUseId = value.str("tool_use_id") ?: return null
            val kind = value.str("kind") ?: return null
            if (kind !in setOf("read_link", "deep_search")) return null
            val content = value.obj("content") ?: return null

            when (content.str("type")) {
                "web_fetch_tool_result_error" -> {
                    val code = content.str("error_code") ?: return null
                    ReplyBlock.WebFetchResult(
                        toolUseId = toolUseId,
                        kind = kind,
                        errorCode = code,
                        signature = value.str("signature"),
                    )
                }

                "web_fetch_result" -> {
                    val url = content.str("url") ?: return null
                    val inner = content.obj("content") ?: return null
                    ReplyBlock.WebFetchResult(
                        toolUseId = toolUseId,
                        kind = kind,
                        url = url,
                        title = inner.str("title") ?: content.str("title"),
                        errorCode = null,
                        signature = value.str("signature"),
                    )
                }

                else -> null
            }
        }

        else -> null
        }
    }

    private fun readDelta(value: JsonObject): Delta? = when (value.str("type")) {
        "text_delta" -> value.str("text")?.let { Delta.Text(it) }
        "thinking_delta" -> value.str("thinking")?.let { Delta.Thinking(it) }
        "signature_delta" -> value.str("signature")?.let { Delta.Signature(it) }
        "citations_delta" -> value["citation"]?.let { readCitation(it) }?.let { Delta.Citations(it) }
        else -> null
    }

    private fun readCitation(value: JsonElement): Citation? {
        val obj = value as? JsonObject ?: return null
        if (obj.str("type") != "web_search_result_location") return null
        val url = obj.str("url") ?: return null
        return Citation(url = url, title = obj.str("title"))
    }

    /** 四个用量字段齐全才采信，与 isUsage 一致 */
    private fun readUsage(value: JsonElement?): Usage? {
        val obj = value as? JsonObject ?: return null
        val input = obj.num("input_tokens") ?: return null
        val cacheCreate = obj.num("cache_creation_input_tokens") ?: return null
        val cacheRead = obj.num("cache_read_input_tokens") ?: return null
        val output = obj.num("output_tokens") ?: return null
        return Usage(
            inputTokens = input,
            cacheCreationInputTokens = cacheCreate,
            cacheReadInputTokens = cacheRead,
            outputTokens = output,
        )
    }

    // ── JSON 取值辅助 ──

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.stringOrNull()

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

    private fun JsonObject.num(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull()

    /** 非负安全整数，对应 isIndex */
    private fun JsonObject.index(): Int? = num("index")?.takeIf { it >= 0 }

    private fun JsonPrimitive.stringOrNull(): String? = if (isString) content else null

    private fun JsonPrimitive.intOrNull(): Int? = content.toIntOrNull()
}
