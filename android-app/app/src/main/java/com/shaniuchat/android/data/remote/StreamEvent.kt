package com.shaniuchat.android.data.remote

import com.shaniuchat.android.domain.model.Citation
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.Usage

/** 内容块增量 */
sealed interface Delta {
    data class Text(val text: String) : Delta
    data class Thinking(val thinking: String) : Delta
    data class Signature(val signature: String) : Delta
    data class Citations(val citation: Citation) : Delta
}

/**
 * 服务端流事件。
 *
 * 未识别或字段不完整的事件在映射阶段就返回 null，不会进入下游，
 * 与 chat-demo 的 parseEvent.ts「静默丢弃」的语义一致。
 */
sealed interface StreamEvent {

    data class MessageStart(val usage: Usage?) : StreamEvent

    /**
     * @param block 可展示的内容块；null 表示该块不落地
     * @param isClientTool 是否为客户端工具调用（tool_use），用于关闭续写能力
     */
    data class ContentBlockStart(
        val index: Int,
        val block: ReplyBlock?,
        val isClientTool: Boolean = false,
    ) : StreamEvent

    data class ContentBlockDelta(val index: Int, val delta: Delta) : StreamEvent

    data class ContentBlockStop(val index: Int) : StreamEvent

    data class MessageDelta(
        val stopReason: String,
        val title: String?,
        val usage: Usage?,
    ) : StreamEvent

    data object MessageStop : StreamEvent
}
