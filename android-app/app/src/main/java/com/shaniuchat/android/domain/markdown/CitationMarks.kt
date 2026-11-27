package com.shaniuchat.android.domain.markdown

/**
 * 引用角标标记。
 *
 * 服务端有两种下发引用角标的方式：
 * 1. 正文里直接给出 `[citation:N]`（chat-demo 依赖此形式）
 * 2. 单独下发 `citations_delta` 事件（不带正文标记），角标位置由事件到达点决定
 *
 * 对形式 2，客户端必须在收到事件的位置插入一个占位标记，否则角标无处安放。
 * 标记选用 ASCII，避免与正文冲突；即使流式分片把标记切开，累积拼接后仍然完整。
 */
object CitationMarks {

    private const val PREFIX = "[[cite:"
    private const val SUFFIX = "]]"

    /** 客户端插入的角标标记 */
    val MARK_PATTERN = Regex("""\[\[cite:(\d+)]]""")

    /** 正文中直接给出的角标标记（chat-demo 兼容） */
    val LEGACY_PATTERN = Regex("""\[citation:(\d+)]""")

    /** 在文本末尾追加第 [index] 个角标（从 1 开始） */
    fun append(text: String, index: Int): String = "$text$PREFIX$index$SUFFIX"

    /** 剔除所有角标标记，用于复制、回传历史与导出 */
    fun strip(text: String): String =
        MARK_PATTERN.replace(text, "").replace(LEGACY_PATTERN, "")
}
