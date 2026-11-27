package com.shaniuchat.android.domain.stream

import com.shaniuchat.android.data.remote.Delta
import com.shaniuchat.android.data.remote.StreamEvent
import com.shaniuchat.android.domain.markdown.CitationMarks
import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.ReplyError
import com.shaniuchat.android.domain.model.ReplyStatus

/**
 * 把流事件折叠进回复。
 *
 * 对照 chat-demo 的 `applyEvent`：
 * - 用本次请求的临时 index 映射到已存块下标，跳过的块不占位
 * - 续写时直接追加到既有内容之后
 * - message_delta 更新结束原因与累计用量
 */
object ReplyAccumulator {

    fun apply(
        reply: AssistantMessage,
        event: StreamEvent,
        now: Long,
        blockIndexes: MutableMap<Int, Int>,
    ): AssistantMessage {
        val next = if (reply.status == ReplyStatus.STREAMING) {
            reply
        } else {
            reply.copy(status = ReplyStatus.STREAMING)
        }

        return when (event) {
            is StreamEvent.MessageStart -> next.copy(usage = event.usage ?: next.usage)

            is StreamEvent.ContentBlockStart -> {
                blockIndexes.remove(event.index)
                val block = event.block
                if (block == null) {
                    // 客户端工具内容不保存，但本轮不能再作为续写前缀
                    return if (event.isClientTool) next.copy(prefix = false) else next
                }
                // thinking 的起始时间以落地时刻为准
                val prepared = if (block is ReplyBlock.Thinking && block.startedAt == 0L) {
                    block.copy(startedAt = now)
                } else {
                    block
                }
                blockIndexes[event.index] = next.blocks.size
                next.copy(blocks = next.blocks + prepared)
            }

            is StreamEvent.ContentBlockDelta -> {
                val index = blockIndexes[event.index] ?: return next
                replyWithBlock(next, index) { block -> mergeDelta(block, event.delta, next) }
            }

            is StreamEvent.ContentBlockStop -> {
                val index = blockIndexes.remove(event.index) ?: return next
                replyWithBlock(next, index) { block ->
                    if (block is ReplyBlock.Thinking && block.endedAt == null) {
                        block.copy(endedAt = now)
                    } else {
                        block
                    }
                }
            }

            is StreamEvent.MessageDelta -> next.copy(
                stopReason = event.stopReason,
                usage = event.usage ?: next.usage,
            )

            StreamEvent.MessageStop -> next
        }
    }

    /**
     * 回复结束。
     *
     * 未结束的思考块以当前时间收尾；服务端返回 refusal 时，
     * 已下发的思考与正文按协议由客户端丢弃，只保留工具块。
     */
    fun settle(
        reply: AssistantMessage,
        status: ReplyStatus,
        now: Long,
        error: ReplyError? = null,
    ): AssistantMessage {
        val blocks = reply.blocks.mapNotNull { block ->
            if (reply.stopReason == "refusal" &&
                (block is ReplyBlock.Thinking || block is ReplyBlock.Text)
            ) {
                return@mapNotNull null
            }
            if (block is ReplyBlock.Thinking && block.endedAt == null) {
                block.copy(endedAt = now)
            } else {
                block
            }
        }
        return reply.copy(status = status, error = error, blocks = blocks)
    }

    private fun mergeDelta(block: ReplyBlock, delta: Delta, reply: AssistantMessage): ReplyBlock = when {
        block is ReplyBlock.Text && delta is Delta.Text ->
            block.copy(text = block.text + delta.text)

        block is ReplyBlock.Thinking && delta is Delta.Thinking ->
            block.copy(thinking = block.thinking + delta.thinking)

        block is ReplyBlock.Thinking && delta is Delta.Signature ->
            block.copy(signature = (block.signature ?: "") + delta.signature)

        // 服务端单独下发引用角标事件时，角标位置由事件到达点决定：
        // 在当前文本末尾插入占位标记，渲染时再转成角标
        block is ReplyBlock.Text && delta is Delta.Citations -> {
            val citationIndex = reply.blocks.sumOf {
                (it as? ReplyBlock.Text)?.citations?.size ?: 0
            } + 1
            block.copy(
                citations = block.citations + delta.citation,
                text = CitationMarks.append(block.text, citationIndex),
            )
        }

        else -> block
    }

    private inline fun replyWithBlock(
        reply: AssistantMessage,
        index: Int,
        transform: (ReplyBlock) -> ReplyBlock,
    ): AssistantMessage {
        val block = reply.blocks.getOrNull(index) ?: return reply
        val updated = transform(block)
        if (updated === block) return reply
        val blocks = reply.blocks.toMutableList()
        blocks[index] = updated
        return reply.copy(blocks = blocks)
    }

    /** 回复里所有文本拼接（剔除角标标记），用于复制与判断是否有内容 */
    fun textOf(reply: AssistantMessage): String =
        reply.blocks.filterIsInstance<ReplyBlock.Text>()
            .joinToString("") { CitationMarks.strip(it.text) }

    /**
     * 这条回复能否作为续写的前缀。
     *
     * 对照 chat-demo 的 `canContinueReply`：
     * - 出现客户端工具调用后本轮不可续写（prefix 会被置否）
     * - 被安全拒绝或以工具调用结束的回复不可续写
     * - 含服务端工具调用/结果的轮次不可续写（上下文里没有这些块的回传形式）
     * - 服务端模板提示不能作为续写前缀
     * - 出错的回复不可续写
     * - **只有被停止或达到输出上限的回复才可续写**：正常说完的回复续写没有意义
     */
    fun canContinue(reply: AssistantMessage): Boolean {
        if (!reply.prefix) return false
        if (reply.stopReason == "refusal" || reply.stopReason == "tool_use") return false
        val blocked = reply.blocks.any { block ->
            block is ReplyBlock.ServerToolUse ||
                block is ReplyBlock.WebSearchResult ||
                block is ReplyBlock.WebFetchResult ||
                (block is ReplyBlock.Text && block.isTemplate)
        }
        if (blocked) return false
        if (reply.status == ReplyStatus.STOPPED) return true
        return reply.status == ReplyStatus.DONE && reply.stopReason == "max_tokens"
    }
}
