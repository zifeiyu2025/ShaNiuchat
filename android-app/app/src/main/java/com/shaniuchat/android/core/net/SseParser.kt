package com.shaniuchat.android.core.net

/**
 * 一个已派发的 SSE 事件。
 *
 * @param event `event` 字段，缺省为 `message`
 * @param data 多行 `data` 以 `\n` 连接
 */
data class SseEvent(
    val event: String,
    val data: String,
    val lastEventId: String,
)

/**
 * SSE（text/event-stream）解析，语义与 chat-demo 的 `sse.ts` 逐条对齐。
 *
 * 实现上按**字节**切行，只对已找到终止符的完整行做 UTF-8 解码。
 * UTF-8 的续字节恒 ≥ 0x80，不可能等于 0x0A/0x0D，且 UTF-8 自同步，
 * 因此不会把多字节字符切断——这比增量 CharsetDecoder 更简单且严格等价。
 *
 * 处理规则：
 * - 行终止符可为 CRLF / LF / 裸 CR
 * - 分片末尾的 CR 可能是 CRLF 的前半，留到下一片判断
 * - 冒号开头为注释，忽略
 * - `data` 多行以 `\n` 连接；`id` 含 NUL 时忽略
 * - 空行派发事件；未以空行结尾的事件按规范丢弃
 * - 流首的 UTF-8 BOM 剥离
 */
class SseParser {

    private companion object {
        const val LF: Byte = 0x0A
        const val CR: Byte = 0x0D
    }

    /** 上一片遗留的、尚未遇到终止符的字节 */
    private var carry = ByteArray(0)

    /** 上一片以 CR 结尾，本片若以 LF 开头需跳过（同属一个 CRLF） */
    private var expectLfAfterCr = false

    private var firstChunk = true

    private val dataBuffer = StringBuilder()
    private var hasData = false
    private var eventType = ""
    private var lastEventId = ""

    fun feed(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size): List<SseEvent> {
        var chunk = if (carry.isEmpty()) {
            bytes.copyOfRange(offset, offset + length)
        } else {
            carry + bytes.copyOfRange(offset, offset + length)
        }
        carry = ByteArray(0)

        if (firstChunk) {
            firstChunk = false
            // TextDecoder 默认剥离 BOM，这里等价处理
            if (chunk.size >= 3 &&
                chunk[0] == 0xEF.toByte() &&
                chunk[1] == 0xBB.toByte() &&
                chunk[2] == 0xBF.toByte()
            ) {
                chunk = chunk.copyOfRange(3, chunk.size)
            }
        }

        if (expectLfAfterCr) {
            expectLfAfterCr = false
            if (chunk.isNotEmpty() && chunk[0] == LF) {
                chunk = chunk.copyOfRange(1, chunk.size)
            }
        }

        val events = mutableListOf<SseEvent>()
        var lineStart = 0
        var i = 0
        while (i < chunk.size) {
            val b = chunk[i]
            if (b == LF || b == CR) {
                val atEnd = i == chunk.size - 1
                // CR 位于片尾时，行内容本身是完整的，先行处理，再等待下一片判断是否为 CRLF
                if (b == CR && atEnd) {
                    expectLfAfterCr = true
                }
                processLine(String(chunk, lineStart, i - lineStart, Charsets.UTF_8))?.let(events::add)
                if (b == CR && !atEnd && chunk[i + 1] == LF) {
                    i++ // 跳过 CRLF 中的 LF
                }
                lineStart = i + 1
            }
            i++
        }

        if (lineStart < chunk.size) {
            carry = chunk.copyOfRange(lineStart, chunk.size)
        }
        return events
    }

    /** 流结束。未以空行结尾的事件按规范丢弃，因此这里只清理状态 */
    fun finish(): List<SseEvent> {
        carry = ByteArray(0)
        dataBuffer.clear()
        hasData = false
        eventType = ""
        return emptyList()
    }

    private fun processLine(line: String): SseEvent? {
        if (line.isEmpty()) {
            return dispatch()
        }
        if (line.startsWith(":")) {
            return null
        }
        val colon = line.indexOf(':')
        val field = if (colon == -1) line else line.substring(0, colon)
        var value = if (colon == -1) "" else line.substring(colon + 1)
        if (value.startsWith(" ")) {
            value = value.substring(1)
        }
        when (field) {
            "data" -> {
                if (hasData) dataBuffer.append('\n')
                dataBuffer.append(value)
                hasData = true
            }
            "event" -> eventType = value
            "id" -> if (!value.contains('\u0000')) lastEventId = value
            else -> Unit
        }
        return null
    }

    private fun dispatch(): SseEvent? {
        if (!hasData) {
            reset()
            return null
        }
        val event = SseEvent(
            event = eventType.ifEmpty { "message" },
            data = dataBuffer.toString(),
            lastEventId = lastEventId,
        )
        reset()
        return event
    }

    private fun reset() {
        dataBuffer.clear()
        hasData = false
        eventType = ""
    }
}
