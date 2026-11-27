package com.shaniuchat.android.core.net

import org.junit.Assert.assertEquals
import org.junit.Test

class SseParserTest {

    /** 把整段文本按固定字节数切片喂入，模拟网络分片 */
    private fun parseInChunks(text: String, chunkSize: Int): List<SseEvent> {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val parser = SseParser()
        val out = mutableListOf<SseEvent>()
        var i = 0
        while (i < bytes.size) {
            val end = minOf(i + chunkSize, bytes.size)
            out += parser.feed(bytes, i, end - i)
            i = end
        }
        out += parser.finish()
        return out
    }

    private val sample = buildString {
        append("event: message_start\n")
        append("data: {\"type\":\"message_start\",\"message\":{\"usage\":{\"input_tokens\":10}}}\n")
        append("\n")
        append(": keep-alive\n")
        append("\n")
        append("event: content_block_delta\r\n")
        append("data: {\"type\":\"content_block_delta\",\"index\":0,\r\n")
        append("data: \"delta\":{\"type\":\"text_delta\",\"text\":\"你好🚀世界\"}}\r\n")
        append("\r\n")
        append("data: {\"type\":\"message_stop\"}\n")
        append("\n")
    }

    @Test
    fun `完整喂入时事件序列正确`() {
        val events = parseInChunks(sample, sample.length)
        assertEquals(3, events.size)

        assertEquals("message_start", events[0].event)
        assertEquals(
            "{\"type\":\"message_start\",\"message\":{\"usage\":{\"input_tokens\":10}}}",
            events[0].data,
        )

        assertEquals("content_block_delta", events[1].event)
        // 多行 data 以 \n 连接
        assertEquals(
            "{\"type\":\"content_block_delta\",\"index\":0,\n\"delta\":{\"type\":\"text_delta\",\"text\":\"你好🚀世界\"}}",
            events[1].data,
        )

        // 缺省 event 字段时为 message
        assertEquals("message", events[2].event)
    }

    @Test
    fun `任意分片大小结果一致`() {
        val expected = parseInChunks(sample, sample.length)
        for (size in listOf(1, 2, 3, 5, 7, 11, 32)) {
            val actual = parseInChunks(sample, size)
            assertEquals("分片大小 $size 时事件数不同", expected.size, actual.size)
            expected.indices.forEach { idx ->
                assertEquals("分片大小 $size 第 $idx 个事件名不同", expected[idx].event, actual[idx].event)
                assertEquals("分片大小 $size 第 $idx 个事件数据不同", expected[idx].data, actual[idx].data)
            }
        }
    }

    @Test
    fun `裸 CR 与 LF 都作为行终止符`() {
        val text = "data: a\rdata: b\r\r"
        val events = parseInChunks(text, text.length)
        assertEquals(1, events.size)
        assertEquals("a\nb", events[0].data)
    }

    @Test
    fun `注释行被忽略`() {
        val text = ": ping\ndata: x\n\n: ping\n\n"
        val events = parseInChunks(text, 1)
        assertEquals(1, events.size)
        assertEquals("x", events[0].data)
    }

    @Test
    fun `未以空行结尾的事件被丢弃`() {
        val text = "data: a\n\ndata: b\n"
        val events = parseInChunks(text, 3)
        assertEquals(1, events.size)
        assertEquals("a", events[0].data)
    }

    @Test
    fun `流首 BOM 被剥离`() {
        val parser = SseParser()
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "data: hi\n\n".toByteArray(Charsets.UTF_8)
        val events = parser.feed(bytes)
        assertEquals(1, events.size)
        // BOM 若未剥离，会粘在字段名上导致该行被当作未知字段而丢失 data
        assertEquals("hi", events[0].data)
    }

    @Test
    fun `id 字段记录且含 NUL 时忽略`() {
        val text = "id: 42\ndata: a\n\nid: bad\u0000id\ndata: b\n\n"
        val events = parseInChunks(text, 4)
        assertEquals(2, events.size)
        assertEquals("42", events[0].lastEventId)
        assertEquals("42", events[1].lastEventId)
    }
}
