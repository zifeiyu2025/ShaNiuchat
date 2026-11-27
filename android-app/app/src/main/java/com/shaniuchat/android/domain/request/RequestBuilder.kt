package com.shaniuchat.android.domain.request

import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.FileAttachmentRef
import com.shaniuchat.android.domain.model.Message
import com.shaniuchat.android.domain.markdown.CitationMarks
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.ReplyStatus
import com.shaniuchat.android.domain.model.UserMessage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * 请求体构造。
 *
 * 对照 chat-demo 的 `reply.ts` + `store.ts` 的 streamReply：
 * 只有「提问 + 有回答的回复」成对的轮次进入上下文，失败或空回答的轮次被丢弃。
 */
object RequestBuilder {

    const val MODEL = "deepseek-flash"
    const val SYSTEM_PROMPT = "该助手为DeepSeek，由深度求索公司创造。"
    const val SAFETY_LEVEL = "high"

    private fun fileBlocks(files: List<FileAttachmentRef>): List<JsonObject> =
        files.mapNotNull { file ->
            val serverId = file.serverId ?: return@mapNotNull null
            buildJsonObject {
                put("type", if (file.isImage) "image" else "document")
                putJsonObject("source") {
                    put("type", "file")
                    put("file_id", serverId)
                }
            }
        }

    private fun userParam(message: UserMessage): JsonObject {
        val blocks = fileBlocks(message.files)
        if (blocks.isEmpty()) {
            return buildJsonObject {
                put("role", "user")
                put("content", message.content)
            }
        }
        return buildJsonObject {
            put("role", "user")
            putJsonArray("content") {
                blocks.forEach { add(it) }
                if (message.content.isNotEmpty()) {
                    add(
                        buildJsonObject {
                            put("type", "text")
                            put("text", message.content)
                        },
                    )
                }
            }
        }
    }

    /** 拼接中的文本块；遇到任何非文本块即结束，与 TS 里 `text = null` 的行为一致 */
    private sealed interface CtxBlock {
        class Text(val buffer: StringBuilder) : CtxBlock
        class Ready(val json: JsonObject) : CtxBlock
    }

    /**
     * assistant 历史块转换：
     * - 历史思考及签名不回传；续写时只保留本轮非空思考及签名
     * - 文本去掉 citations；相邻文本拼接，被其他块隔开的文本之间留空行
     * - 只回传 kind=read_link 的工具调用与结果，缺签名的一对同时丢弃
     */
    private fun assistantParam(
        reply: AssistantMessage,
        prefix: Boolean,
        thinking: Boolean,
    ): JsonObject? {
        val unsignedReadLinks = reply.blocks
            .filterIsInstance<ReplyBlock.WebFetchResult>()
            .filter { it.kind == "read_link" && it.errorCode == null && it.signature.isNullOrBlank() }
            .map { it.toolUseId }
            .toSet()

        val ctx = mutableListOf<CtxBlock>()
        var pending: StringBuilder? = null

        reply.blocks.forEach { block ->
            // 空思考不改变续写位置，也不应把两段正文隔开
            if (prefix && block is ReplyBlock.Thinking && block.thinking.isBlank()) {
                return@forEach
            }

            if (block is ReplyBlock.Text) {
                if (pending != null) {
                    pending!!.append(CitationMarks.strip(block.text))
                } else {
                    val lastIsText = (ctx.lastOrNull() as? CtxBlock.Text) != null
                    val buffer = StringBuilder()
                    if (lastIsText) buffer.append("\n\n")
                    buffer.append(CitationMarks.strip(block.text))
                    pending = buffer
                    ctx += CtxBlock.Text(buffer)
                }
                return@forEach
            }

            pending = null

            when {
                prefix && thinking && block is ReplyBlock.Thinking -> {
                    ctx += CtxBlock.Ready(
                        buildJsonObject {
                            put("type", "thinking")
                            put("thinking", block.thinking)
                            put("signature", block.signature ?: "")
                        },
                    )
                }

                block is ReplyBlock.ServerToolUse &&
                    block.kind == "read_link" &&
                    block.id !in unsignedReadLinks -> {
                    ctx += CtxBlock.Ready(
                        buildJsonObject {
                            put("type", "server_tool_use")
                            put("id", block.id)
                            put("name", block.name)
                            put("kind", block.kind)
                            putJsonObject("input") {
                                put("action", "read_link")
                                block.url?.let { put("url", it) }
                            }
                        },
                    )
                }

                block is ReplyBlock.WebFetchResult &&
                    block.kind == "read_link" &&
                    block.toolUseId !in unsignedReadLinks -> {
                    ctx += CtxBlock.Ready(
                        buildJsonObject {
                            put("type", "web_fetch_tool_result")
                            put("tool_use_id", block.toolUseId)
                            put("kind", block.kind)
                            block.signature?.let { put("signature", it) }
                            putJsonObject("content") {
                                put("type", "web_fetch_result")
                                block.url?.let { put("url", it) }
                                putJsonObject("content") {
                                    block.title?.let { put("title", it) }
                                }
                            }
                        },
                    )
                }
            }
        }

        val content = ctx.mapNotNull { item ->
            when (item) {
                is CtxBlock.Text -> if (item.buffer.isEmpty().not()) {
                    buildJsonObject {
                        put("type", "text")
                        put("text", item.buffer.toString())
                    }
                } else {
                    null
                }

                is CtxBlock.Ready -> item.json
            }
        }

        if (content.isEmpty()) return null
        return buildJsonObject {
            put("role", "assistant")
            putJsonArray("content") { content.forEach { add(it) } }
        }
    }

    private fun hasTemplateText(reply: AssistantMessage): Boolean =
        reply.blocks.any { it is ReplyBlock.Text && it.isTemplate }

    private fun replyText(reply: AssistantMessage): String =
        reply.blocks.filterIsInstance<ReplyBlock.Text>()
            .joinToString("") { CitationMarks.strip(it.text) }

    /** 已结束或停止、且有正文的回复才进入上下文；被安全拒绝的轮次不回传 */
    private fun isUsableReply(message: Message): Boolean {
        if (message !is AssistantMessage) return false
        if (message.status != ReplyStatus.DONE && message.status != ReplyStatus.STOPPED) return false
        if (message.stopReason == "refusal") return false
        if (hasTemplateText(message)) return false
        return replyText(message).isNotEmpty()
    }

    /** 历史中可用的轮次：提问后紧跟可用回答 */
    private fun contextRounds(history: List<Message>): List<Pair<UserMessage, AssistantMessage>> {
        val rounds = mutableListOf<Pair<UserMessage, AssistantMessage>>()
        var i = 0
        while (i + 1 < history.size) {
            val user = history[i]
            val reply = history[i + 1]
            if (user is UserMessage && isUsableReply(reply)) {
                rounds += user to (reply as AssistantMessage)
                i += 2
            } else {
                i += 1
            }
        }
        return rounds
    }

    /**
     * 构造 messages 数组。
     *
     * @param prefix 续写时的本轮回复快照；非空且 prefix=true 时追加在末尾
     */
    fun buildMessages(
        history: List<Message>,
        question: UserMessage,
        prefix: AssistantMessage? = null,
        thinking: Boolean = prefix?.thinking ?: false,
        latestReminder: String? = null,
    ): List<JsonObject> {
        val messages = mutableListOf<JsonObject>()
        var previousReminder: String? = null

        fun appendReminder(reminder: String?) {
            // 仅在首次出现或内容变化时插入快照
            if (!reminder.isNullOrEmpty() && reminder != previousReminder) {
                messages += buildJsonObject {
                    put("role", "latest_reminder")
                    put("content", reminder)
                }
                previousReminder = reminder
            }
        }

        contextRounds(history).forEach { (user, reply) ->
            // 提问没有文字、附件也都没有 serverId 时，整轮省略
            if (user.content.isEmpty() && fileBlocks(user.files).isEmpty()) {
                return@forEach
            }
            appendReminder(reply.latestReminder)
            messages += userParam(user)
            assistantParam(reply, prefix = false, thinking = false)?.let { messages += it }
        }

        appendReminder(latestReminder)
        messages += userParam(question)

        if (prefix != null && prefix.prefix) {
            val assistant = assistantParam(prefix, prefix = true, thinking = thinking)
            // 没有非空正文或有效思考时重发原问题，避免服务端拒绝空 prefill
            val hasContent = assistant != null &&
                (assistant["content"] as? kotlinx.serialization.json.JsonArray)
                    ?.any { element ->
                        val obj = element as? JsonObject ?: return@any false
                        val type = (obj["type"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                        val text = when (type) {
                            "text" -> (obj["text"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                            "thinking" -> (obj["thinking"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                            else -> null
                        }
                        !text.isNullOrBlank()
                    } == true
            if (hasContent) messages += assistant
        }

        return messages
    }

    /** 构造完整请求体（不含 stream 字段，由调用方追加） */
    fun buildBody(
        history: List<Message>,
        question: UserMessage,
        prefix: AssistantMessage? = null,
        thinking: Boolean = prefix?.thinking ?: false,
        search: Boolean = false,
        latestReminder: String? = null,
        requestTitle: Boolean = false,
    ): JsonObject {
        val messages = buildMessages(history, question, prefix, thinking, latestReminder)
        return buildJsonObject {
            put("model", MODEL)
            put("system", SYSTEM_PROMPT)
            putJsonArray("messages") { messages.forEach { add(it) } }
            putJsonObject("thinking") {
                put("type", if (thinking) "enabled" else "disabled")
            }
            putJsonObject("safety_check") { put("level", SAFETY_LEVEL) }
            putJsonArray("tools") {
                add(
                    buildJsonObject {
                        put("type", "deepseek_read_url")
                        put("name", "deepseek_read_url")
                    },
                )
                if (search) {
                    add(
                        buildJsonObject {
                            put("type", "deepseek_web_search")
                            put("name", "deepseek_web_search")
                        },
                    )
                }
            }
            if (requestTitle) {
                putJsonObject("title") { put("enabled", true) }
            }
            put("stream", true)
        }
    }

    /**
     * 本轮提醒：日期、星期、位置、平台、语言，逗号分隔。
     * 与 chat-demo 的 createLatestReminder 一致。
     * 注意：服务端只接受 platform 为 'App' 或 'Web'（写成 Android 会返回 400），
     * 原生客户端应使用 'App'。
     */
    fun latestReminder(
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
        location: String = "",
        language: String = "中文",
    ): String {
        val now = java.time.ZonedDateTime.now(zoneId)
        val date = now.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        val weekday = now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE", java.util.Locale.CHINA))
        return listOf(date, weekday, location, "App", language).joinToString(",")
    }
}
